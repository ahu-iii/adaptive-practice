package com.blaise.practice.service;

import com.blaise.practice.dao.KnowledgePointDao;
import com.blaise.practice.dao.QuestionDao;
import com.blaise.practice.model.KnowledgePoint;
import com.blaise.practice.model.Page;
import com.blaise.practice.model.Question;
import com.blaise.practice.model.QuestionQuery;
import com.blaise.practice.model.QuestionSource;
import com.blaise.practice.model.QuestionStatus;

import java.sql.SQLException;
import java.util.Map;

/** 题库（教师端）。所有按 id 的操作都带当前教师 id，在 SQL 里校验归属。 */
public class QuestionService {

    private final QuestionDao questionDao = new QuestionDao();
    private final KnowledgePointDao kpDao = new KnowledgePointDao();
    private final CourseService courseService = new CourseService();

    public Page<Question> page(QuestionQuery query, long teacherId) throws SQLException {
        if (query.getCourseId() != null) {
            courseService.requireOwned(query.getCourseId(), teacherId);
        }
        return questionDao.page(query, teacherId);
    }

    public Question require(long id, long teacherId) throws SQLException {
        Question q = questionDao.findOwned(id, teacherId);
        if (q == null) {
            throw BizException.notFound("题目不存在，或者不属于你任教的课程");
        }
        return q;
    }

    /**
     * 新建（id 为空）或修改题目。内容不合格时返回“字段 → 提示”，不抛异常，方便表单原样回显；
     * 成功返回空 Map，新建的题目 id 回填到 q。修改时课程不能变，以库里的为准。
     */
    public Map<String, String> save(Question q, long teacherId) throws SQLException {
        if (q.getId() != null) {
            Question existing = require(q.getId(), teacherId);
            q.setCourseId(existing.getCourseId());
        } else {
            if (q.getCourseId() == null) {
                throw new BizException("请选择课程");
            }
            courseService.requireOwned(q.getCourseId(), teacherId);
        }
        if (q.getType() != null && !q.getType().isChoice()) {
            q.setOptionsJson(null);
        }
        if (q.getAnalysis() != null && q.getAnalysis().isBlank()) {
            q.setAnalysis(null);
        }

        Map<String, String> errors = QuestionValidator.validate(q);
        if (q.getKpId() != null) {
            KnowledgePoint kp = kpDao.findOwned(q.getKpId(), teacherId);
            if (kp == null || !kp.getCourseId().equals(q.getCourseId())) {
                errors.put("kpId", "这个知识点不属于本课程，请重新选择");
            }
        }
        if (!errors.isEmpty()) {
            return errors;
        }

        if (q.getId() == null) {
            q.setStatus(QuestionStatus.ENABLED);
            q.setSource(QuestionSource.MANUAL);
            q.setCreatedBy(teacherId);
            q.setId(questionDao.insert(q));
        } else {
            questionDao.updateOwned(q, teacherId);
        }
        return errors;
    }

    /** 按状态机改状态（M2 只用到 启用 ⇄ 停用）。 */
    public Question changeStatus(long id, long teacherId, QuestionStatus target) throws SQLException {
        Question q = require(id, teacherId);
        if (!q.getStatus().canChangeTo(target)) {
            throw new BizException("“" + q.getStatus().getLabel() + "”的题目不能改为“" + target.getLabel() + "”");
        }
        if (questionDao.updateStatusOwned(id, teacherId, q.getStatus(), target) == 0) {
            throw new BizException("题目状态刚刚被修改过，请刷新页面后再试");
        }
        q.setStatus(target);
        return q;
    }

    /** 被练习引用过的题不能物理删除，只能停用（spec §3.1）。 */
    public void delete(long id, long teacherId) throws SQLException {
        require(id, teacherId);
        if (questionDao.deleteOwnedIfUnreferenced(id, teacherId) == 0) {
            if (questionDao.isReferenced(id)) {
                throw new BizException("这道题已经被练习用过，不能删除；不想再用可以停用它");
            }
            throw BizException.notFound("题目不存在，或者已经被删除");
        }
    }
}
