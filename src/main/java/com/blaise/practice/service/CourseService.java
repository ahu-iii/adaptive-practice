package com.blaise.practice.service;

import com.blaise.practice.dao.CourseDao;
import com.blaise.practice.dao.UserDao;
import com.blaise.practice.model.Course;
import com.blaise.practice.model.Role;
import com.blaise.practice.model.User;
import com.blaise.practice.util.TxManager;

import java.sql.SQLException;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** 课程：管理员建课、指定任课教师、维护选课学生；教师只能看到自己任教的课程。 */
public class CourseService {

    private final CourseDao courseDao = new CourseDao();
    private final UserDao userDao = new UserDao();

    public List<Course> listAll() throws SQLException {
        return courseDao.findAll();
    }

    public List<Course> listByTeacher(long teacherId) throws SQLException {
        return courseDao.findByTeacher(teacherId);
    }

    /** 教师端所有按课程 id 的操作都先过这里；不是自己的课和不存在一样处理，不暴露别人课程的存在。 */
    public Course requireOwned(long courseId, long teacherId) throws SQLException {
        Course course = courseDao.findOwned(courseId, teacherId);
        if (course == null) {
            throw BizException.notFound("课程不存在，或者你不是这门课的任课教师");
        }
        return course;
    }

    public Course require(long courseId) throws SQLException {
        Course course = courseDao.findById(courseId);
        if (course == null) {
            throw BizException.notFound("课程不存在");
        }
        return course;
    }

    public List<Long> studentIds(long courseId) throws SQLException {
        return courseDao.findStudentIds(courseId);
    }

    public List<User> teacherOptions() throws SQLException {
        return userDao.findActiveByRole(Role.TEACHER);
    }

    public List<User> studentOptions() throws SQLException {
        return userDao.findActiveByRole(Role.STUDENT);
    }

    /** 新建或修改课程，并整体替换选课学生。返回课程 id。 */
    public long save(Course course, Collection<Long> studentIds) throws SQLException {
        String name = course.getName() == null ? "" : course.getName().trim();
        if (name.isEmpty()) {
            throw new BizException("请填写课程名称");
        }
        if (name.length() > 100) {
            throw new BizException("课程名称不能超过 100 字");
        }
        String description = course.getDescription() == null ? null : course.getDescription().trim();
        if (description != null && description.length() > 500) {
            throw new BizException("课程简介不能超过 500 字");
        }
        course.setName(name);
        course.setDescription(description == null || description.isEmpty() ? null : description);

        if (course.getTeacherId() == null || teacherOptions().stream()
                .noneMatch(t -> t.getId().equals(course.getTeacherId()))) {
            throw new BizException("请选择任课教师（只能选正常状态的教师账号）");
        }
        Set<Long> validStudents = studentOptions().stream().map(User::getId).collect(Collectors.toSet());
        Set<Long> students = new LinkedHashSet<>(studentIds);
        if (!validStudents.containsAll(students)) {
            throw new BizException("选课名单里有不存在或已停用的学生，请刷新页面后重新选择");
        }

        if (course.getId() != null) {
            require(course.getId());
        }
        return TxManager.inTx(() -> {
            long id;
            if (course.getId() == null) {
                id = courseDao.insert(course);
            } else {
                courseDao.update(course);
                id = course.getId();
            }
            courseDao.deleteStudents(id);
            courseDao.insertStudents(id, students);
            return id;
        });
    }

    /** 只能删空课程：有知识点、题目或练习时拒绝，避免误删整门课的数据。 */
    public void delete(long courseId) throws SQLException {
        Course course = require(courseId);
        int practices = courseDao.countPractices(courseId);
        if (course.getKpCount() > 0 || course.getQuestionCount() > 0 || practices > 0) {
            throw new BizException("“" + course.getName() + "”下还有 " + course.getKpCount() + " 个知识点、"
                    + course.getQuestionCount() + " 道题、" + practices + " 次练习，不能删除");
        }
        TxManager.inTx(() -> {
            courseDao.deleteStudents(courseId);
            courseDao.delete(courseId);
            return null;
        });
    }
}
