package com.blaise.wrongbook.service;

import com.blaise.wrongbook.dao.UserDao;
import com.blaise.wrongbook.model.LoginUser;
import com.blaise.wrongbook.model.User;
import com.blaise.wrongbook.model.UserStatus;
import org.mindrot.jbcrypt.BCrypt;

import java.sql.SQLException;

public class UserService {

    private final UserDao userDao = new UserDao();

    /** 用户名或密码错误时统一提示，不暴露“用户名不存在”。 */
    public LoginUser login(String username, String password) throws SQLException {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            throw new BizException("请输入用户名和密码");
        }
        User user = userDao.findByUsername(username.trim());
        if (user == null || !BCrypt.checkpw(password, user.getPasswordHash())) {
            throw new BizException("用户名或密码错误");
        }
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new BizException("账号已被停用，请联系管理员");
        }
        return LoginUser.of(user);
    }
}
