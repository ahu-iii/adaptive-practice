package com.blaise.practice.service;

import com.blaise.practice.dao.KnowledgePointDao;
import com.blaise.practice.model.KnowledgePoint;
import com.blaise.practice.util.TxManager;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 知识点（两级树）。所有写操作先校验课程归属。 */
public class KnowledgePointService {

    private static final int MAX_NAME = 100;

    private final KnowledgePointDao kpDao = new KnowledgePointDao();
    private final CourseService courseService = new CourseService();

    /** 课程的知识点树：一级知识点列表，二级挂在 children 里。 */
    public List<KnowledgePoint> tree(long courseId) throws SQLException {
        Map<Long, KnowledgePoint> top = new LinkedHashMap<>();
        List<KnowledgePoint> all = kpDao.findByCourse(courseId);
        for (KnowledgePoint kp : all) {
            if (kp.isTopLevel()) {
                top.put(kp.getId(), kp);
            }
        }
        for (KnowledgePoint kp : all) {
            if (!kp.isTopLevel() && top.containsKey(kp.getParentId())) {
                top.get(kp.getParentId()).getChildren().add(kp);
            }
        }
        return new ArrayList<>(top.values());
    }

    /** 扁平列表（一级在前、子级紧随其后），给下拉框用。 */
    public List<KnowledgePoint> listByCourse(long courseId) throws SQLException {
        return kpDao.findByCourse(courseId);
    }

    public List<KnowledgePoint> listByTeacher(long teacherId) throws SQLException {
        return kpDao.findByTeacher(teacherId);
    }

    public KnowledgePoint requireOwned(long id, long teacherId) throws SQLException {
        KnowledgePoint kp = kpDao.findOwned(id, teacherId);
        if (kp == null) {
            throw BizException.notFound("知识点不存在，或者不属于你任教的课程");
        }
        return kp;
    }

    public long add(long teacherId, long courseId, Long parentId, String name) throws SQLException {
        courseService.requireOwned(courseId, teacherId);
        String n = checkName(name);
        if (parentId != null) {
            KnowledgePoint parent = requireOwned(parentId, teacherId);
            if (parent.getCourseId() != courseId) {
                throw new BizException("上级知识点不属于这门课");
            }
            if (!parent.isTopLevel()) {
                throw new BizException("知识点只有两级，不能在二级知识点下面再加");
            }
        }
        List<KnowledgePoint> siblings = kpDao.findSiblings(courseId, parentId);
        checkUnique(siblings, n, null);

        KnowledgePoint kp = new KnowledgePoint();
        kp.setCourseId(courseId);
        kp.setParentId(parentId);
        kp.setName(n);
        kp.setSort(siblings.stream().mapToInt(KnowledgePoint::getSort).max().orElse(0) + 1);
        return kpDao.insert(kp);
    }

    public KnowledgePoint rename(long teacherId, long id, String name) throws SQLException {
        KnowledgePoint kp = requireOwned(id, teacherId);
        String n = checkName(name);
        checkUnique(kpDao.findSiblings(kp.getCourseId(), kp.getParentId()), n, id);
        kpDao.rename(id, n);
        return kp;
    }

    /** 和相邻的兄弟节点交换位置；顺带把这一组的排序号重排成 1、2、3…。 */
    public KnowledgePoint move(long teacherId, long id, boolean up) throws SQLException {
        KnowledgePoint kp = requireOwned(id, teacherId);
        List<KnowledgePoint> siblings = new ArrayList<>(kpDao.findSiblings(kp.getCourseId(), kp.getParentId()));
        int index = -1;
        for (int i = 0; i < siblings.size(); i++) {
            if (siblings.get(i).getId() == id) {
                index = i;
            }
        }
        int target = up ? index - 1 : index + 1;
        if (index < 0 || target < 0 || target >= siblings.size()) {
            return kp;
        }
        siblings.set(index, siblings.set(target, siblings.get(index)));
        TxManager.inTx(() -> {
            for (int i = 0; i < siblings.size(); i++) {
                kpDao.updateSort(siblings.get(i).getId(), i + 1);
            }
            return null;
        });
        return kp;
    }

    /** 只能删叶子：有子知识点或题目时拒绝，题目不能变成“无知识点”。 */
    public KnowledgePoint delete(long teacherId, long id) throws SQLException {
        KnowledgePoint kp = requireOwned(id, teacherId);
        int children = kpDao.countChildren(id);
        if (children > 0) {
            throw new BizException("“" + kp.getName() + "”下还有 " + children + " 个子知识点，先删除或移走它们");
        }
        if (kp.getQuestionCount() > 0) {
            throw new BizException("“" + kp.getName() + "”下还有 " + kp.getQuestionCount()
                    + " 道题，先在题库里把这些题改到其他知识点");
        }
        kpDao.delete(id);
        return kp;
    }

    private static String checkName(String name) {
        String n = name == null ? "" : name.trim();
        if (n.isEmpty()) {
            throw new BizException("请填写知识点名称");
        }
        if (n.length() > MAX_NAME) {
            throw new BizException("知识点名称不能超过 " + MAX_NAME + " 字");
        }
        if (n.contains("/") || n.contains("／")) {
            // Excel 导入用“一级/二级”定位知识点，名称里不能有斜杠
            throw new BizException("知识点名称里不能有斜杠“/”");
        }
        return n;
    }

    private static void checkUnique(List<KnowledgePoint> siblings, String name, Long selfId) {
        boolean dup = siblings.stream()
                .anyMatch(s -> s.getName().equals(name) && !Objects.equals(s.getId(), selfId));
        if (dup) {
            throw new BizException("同级下已存在“" + name + "”，请使用其他名称");
        }
    }
}
