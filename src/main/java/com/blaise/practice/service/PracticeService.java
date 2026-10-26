package com.blaise.practice.service;

import com.blaise.practice.dao.PracticeDao;
import com.blaise.practice.dao.PracticeQuestionDao;
import com.blaise.practice.model.KnowledgePoint;
import com.blaise.practice.model.Practice;
import com.blaise.practice.model.PracticeQuestion;
import com.blaise.practice.model.PracticeStatus;
import com.blaise.practice.model.RandomQuota;
import com.blaise.practice.util.Scores;
import com.blaise.practice.util.TxManager;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 练习管理（教师端）：建草稿、组卷（手动挑题 / 随机抽题）、发布时写试卷快照、撤回、删除草稿。
 * 修改试卷的操作都在事务里先锁住练习（{@link PracticeDao#lockOwned}），同时校验归属和状态。
 */
public class PracticeService {

    private final PracticeDao practiceDao = new PracticeDao();
    private final PracticeQuestionDao pqDao = new PracticeQuestionDao();
    private final CourseService courseService = new CourseService();
    private final KnowledgePointService kpService = new KnowledgePointService();

    public List<Practice> list(long teacherId, Long courseId, PracticeStatus status) throws SQLException {
        if (courseId != null) {
            courseService.requireOwned(courseId, teacherId);
        }
        return practiceDao.findByTeacher(teacherId, courseId, status);
    }

    public Practice require(long id, long teacherId) throws SQLException {
        Practice p = practiceDao.findOwned(id, teacherId);
        if (p == null) {
            throw BizException.notFound("练习不存在，或者不属于你任教的课程");
        }
        return p;
    }

    public List<PracticeQuestion> questions(long practiceId) throws SQLException {
        return pqDao.findByPractice(practiceId);
    }

    public Set<Long> questionIds(long practiceId) throws SQLException {
        return pqDao.findQuestionIds(practiceId);
    }

    /** 新建草稿，返回 id。 */
    public long create(Practice p, long teacherId) throws SQLException {
        if (p.getCourseId() == null) {
            throw new BizException("请选择课程");
        }
        courseService.requireOwned(p.getCourseId(), teacherId);
        checkInfo(p);
        p.setCreatedBy(teacherId);
        return practiceDao.insert(p);
    }

    /** 改草稿的标题和作答时间。 */
    public void updateInfo(Practice p, long teacherId) {
        checkInfo(p);
        TxManager.inTx(() -> {
            lockDraft(p.getId(), teacherId);
            practiceDao.updateDraftInfo(p);
            return null;
        });
    }

    /**
     * 从题库手动挑题加进试卷。已在试卷里的跳过；停用的、别的课程的题在 SQL 里就加不进去。
     *
     * @return 实际加入的题数
     */
    public int addQuestions(long id, long teacherId, List<Long> questionIds) {
        return TxManager.inTx(() -> {
            Practice p = lockDraft(id, teacherId);
            Set<Long> existing = pqDao.findQuestionIds(id);
            Set<Long> toAdd = new LinkedHashSet<>(questionIds);
            toAdd.removeAll(existing);
            checkCapacity(existing.size(), toAdd.size());
            return insertAll(p, toAdd);
        });
    }

    /**
     * 随机组卷：按配额抽题，追加到试卷末尾。任何一条配额题量不够就一道都不加，结果里带上每条缺几道。
     * 配额里的知识点必须属于这门课。
     */
    public RandomAssembler.Result randomAdd(long id, long teacherId, List<RandomQuota> quotas) {
        if (quotas.isEmpty()) {
            throw new BizException("至少填一条抽题规则：选知识点，再填要抽几道");
        }
        return TxManager.inTx(() -> {
            Practice p = lockDraft(id, teacherId);
            Map<Long, KnowledgePoint> kps = kpService.listByCourse(p.getCourseId()).stream()
                    .collect(Collectors.toMap(KnowledgePoint::getId, Function.identity()));
            int total = 0;
            List<List<Long>> pools = new ArrayList<>();
            for (RandomQuota q : quotas) {
                KnowledgePoint kp = kps.get(q.getKpId());
                if (kp == null) {
                    throw new BizException("抽题规则里的知识点不属于这门课，请刷新页面后重新选择");
                }
                if (q.getCount() < 1 || q.getCount() > PracticeRules.MAX_QUOTA_COUNT) {
                    throw new BizException("每条规则抽 1–" + PracticeRules.MAX_QUOTA_COUNT + " 道题");
                }
                q.setKpName(kp.getFullName());
                total += q.getCount();
                pools.add(pqDao.findCandidateIds(p.getCourseId(), id, q));
            }
            checkCapacity(pqDao.findQuestionIds(id).size(), total);

            RandomAssembler.Result result = RandomAssembler.pick(quotas, pools, new SecureRandom());
            if (result.isOk()) {
                insertAll(p, result.getPicked());
            }
            return result;
        });
    }

    /** 批量改分值，key 是题号。有一个不合法就整体不改。 */
    public void updateScores(long id, long teacherId, Map<Integer, String> scoreTexts) {
        Map<Integer, BigDecimal> scores = new TreeMap<>();
        for (Map.Entry<Integer, String> e : scoreTexts.entrySet()) {
            BigDecimal score = Scores.parse(e.getValue());
            if (score == null) {
                throw new BizException("第 " + e.getKey() + " 题的分值不对：要在 " + Scores.format(Scores.MIN) + "–"
                        + Scores.format(Scores.MAX) + " 之间，最多一位小数");
            }
            scores.put(e.getKey(), score);
        }
        TxManager.inTx(() -> {
            lockDraft(id, teacherId);
            for (Map.Entry<Integer, BigDecimal> e : scores.entrySet()) {
                pqDao.updateScore(id, e.getKey(), e.getValue());
            }
            return null;
        });
    }

    /** 上移 / 下移一题；已经在最前或最后时不动。 */
    public void move(long id, long teacherId, int seq, boolean up) {
        TxManager.inTx(() -> {
            lockDraft(id, teacherId);
            int last = pqDao.maxSeq(id);
            int target = up ? seq - 1 : seq + 1;
            if (seq >= 1 && seq <= last && target >= 1 && target <= last) {
                pqDao.swap(id, seq, target);
            }
            return null;
        });
    }

    public void remove(long id, long teacherId, int seq) {
        TxManager.inTx(() -> {
            lockDraft(id, teacherId);
            if (pqDao.remove(id, seq) == 0) {
                throw new BizException("这道题已经不在试卷里了，请刷新页面");
            }
            return null;
        });
    }

    /**
     * 发布（spec §3.2）：至少 1 题、截止时间晚于现在、题目都还是已启用。
     * 在同一个事务里把每道题的当前内容写进快照，再改状态；之后改题不影响这份试卷。
     */
    public void publish(long id, long teacherId) {
        TxManager.inTx(() -> {
            Practice p = lockDraft(id, teacherId);
            LocalDateTime now = LocalDateTime.now();
            String timeError = PracticeRules.checkTimes(p.getStartAt(), p.getEndAt(), now, true);
            if (timeError != null) {
                throw new BizException(timeError);
            }
            List<PracticeQuestion> rows = pqDao.findByPractice(id);
            if (rows.isEmpty()) {
                throw new BizException("试卷里还没有题，至少加 1 道题才能发布");
            }
            List<String> unavailable = rows.stream()
                    .filter(PracticeQuestion::isUnavailable)
                    .map(r -> String.valueOf(r.getSeq()))
                    .toList();
            if (!unavailable.isEmpty()) {
                throw new BizException("第 " + String.join("、", unavailable)
                        + " 题在题库里已停用，请移除或重新启用后再发布");
            }
            for (PracticeQuestion row : rows) {
                pqDao.writeSnapshot(id, row.getSeq(), row.getContent().toJson());
            }
            practiceDao.markPublished(id, now);
            return null;
        });
    }

    /** 撤回为草稿：只有还没有学生开始作答时才允许；快照清掉，重新发布时按当时的题目再拍一次。 */
    public void withdraw(long id, long teacherId) {
        TxManager.inTx(() -> {
            PracticeStatus status = practiceDao.lockOwned(id, teacherId);
            if (status == null) {
                throw BizException.notFound("练习不存在，或者不属于你任教的课程");
            }
            if (status != PracticeStatus.PUBLISHED) {
                throw new BizException("“" + status.getLabel() + "”的练习不能撤回");
            }
            if (practiceDao.withdrawIfNotStarted(id) == 0) {
                throw new BizException("已经有学生开始作答，不能撤回了");
            }
            pqDao.clearSnapshots(id);
            return null;
        });
    }

    /** 只能删草稿；发布过的练习先撤回才能删。 */
    public void delete(long id, long teacherId) {
        TxManager.inTx(() -> {
            lockDraft(id, teacherId);
            pqDao.deleteByPractice(id);
            practiceDao.deleteDraft(id);
            return null;
        });
    }

    /** 随机组卷页的参考表：每个知识点各难度还有几道可抽，一级知识点的数字包括它的子知识点。 */
    public List<KpAvailability> availability(long courseId, long practiceId) throws SQLException {
        Map<Long, int[]> counts = pqDao.countAvailable(courseId, practiceId);
        List<KpAvailability> rows = new ArrayList<>();
        for (KnowledgePoint top : kpService.tree(courseId)) {
            int[] sum = counts.getOrDefault(top.getId(), new int[4]).clone();
            List<KpAvailability> children = new ArrayList<>();
            for (KnowledgePoint child : top.getChildren()) {
                int[] c = counts.getOrDefault(child.getId(), new int[4]);
                for (int d = 1; d <= 3; d++) {
                    sum[d] += c[d];
                }
                children.add(new KpAvailability(child.getId(), child.getName(), false, c));
            }
            rows.add(new KpAvailability(top.getId(), top.getName(), true, sum));
            rows.addAll(children);
        }
        return rows;
    }

    // ---------- 内部 ----------

    /** 锁住练习并确认是自己课程的草稿；返回练习（含课程 id 和时间）。必须在事务里调用。 */
    private Practice lockDraft(long id, long teacherId) throws SQLException {
        PracticeStatus status = practiceDao.lockOwned(id, teacherId);
        if (status == null) {
            throw BizException.notFound("练习不存在，或者不属于你任教的课程");
        }
        if (status != PracticeStatus.DRAFT) {
            throw new BizException(notEditableMessage(status));
        }
        return practiceDao.findOwned(id, teacherId);
    }

    /** 非草稿不能改试卷时的提示：已发布的还可能撤回，已截止、已出分的不能。 */
    public static String notEditableMessage(PracticeStatus status) {
        return status == PracticeStatus.PUBLISHED
                ? "练习已发布，不能再修改试卷；还没有学生开始作答时，可以先撤回为草稿再改"
                : "练习“" + status.getLabel() + "”，不能再修改试卷";
    }

    private int insertAll(Practice p, Iterable<Long> questionIds) throws SQLException {
        int seq = pqDao.maxSeq(p.getId());
        int added = 0;
        for (Long qid : questionIds) {
            if (pqDao.insertIfEnabled(p.getId(), seq + 1, qid, p.getCourseId(), PracticeRules.DEFAULT_SCORES) == 1) {
                seq++;
                added++;
            }
        }
        return added;
    }

    private static void checkCapacity(int existing, int adding) {
        if (existing + adding > PracticeRules.MAX_QUESTIONS) {
            throw new BizException("一份试卷最多 " + PracticeRules.MAX_QUESTIONS + " 道题，现在已有 " + existing
                    + " 道，最多还能加 " + Math.max(0, PracticeRules.MAX_QUESTIONS - existing) + " 道");
        }
    }

    private static void checkInfo(Practice p) {
        String title = p.getTitle() == null ? null : p.getTitle().strip();
        p.setTitle(title);
        String error = PracticeRules.checkTitle(title);
        if (error == null) {
            error = PracticeRules.checkTimes(p.getStartAt(), p.getEndAt(), LocalDateTime.now(), false);
        }
        if (error != null) {
            throw new BizException(error);
        }
    }

    /** 知识点可抽题量的一行。普通类 + getter，JSP 的 EL 才读得到。 */
    public static class KpAvailability {
        private final long kpId;
        private final String name;
        private final boolean topLevel;
        private final int[] counts;

        KpAvailability(long kpId, String name, boolean topLevel, int[] counts) {
            this.kpId = kpId;
            this.name = name;
            this.topLevel = topLevel;
            this.counts = counts;
        }

        public long getKpId() {
            return kpId;
        }

        public String getName() {
            return name;
        }

        public boolean isTopLevel() {
            return topLevel;
        }

        public int getEasy() {
            return counts[1];
        }

        public int getMedium() {
            return counts[2];
        }

        public int getHard() {
            return counts[3];
        }

        public int getTotal() {
            return counts[1] + counts[2] + counts[3];
        }
    }
}
