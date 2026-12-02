package com.yiluren.common;

import com.yiluren.entity.SysUser;
import com.yiluren.mapper.SysUserMapper;
import com.yiluren.util.SecurityUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/** 登录拦截器：校验 JWT，把当前用户放进 request 属性 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private final SysUserMapper userMapper;

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse resp, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(req.getMethod())) return true;

        String path = req.getRequestURI();
        if (path.startsWith("/api/auth/login") || path.startsWith("/api/auth/register")
                || path.equals("/api/health")) return true;

        String token = req.getHeader("Authorization");
        if (token == null || token.isEmpty()) token = req.getHeader("token");
        Long uid = SecurityUtils.verify(token);
        if (uid == null) {
            write(resp, 401, "登录已过期，请重新登录");
            return false;
        }
        SysUser user = userMapper.selectById(uid);
        if (user == null || user.getStatus() != 0) {
            write(resp, 401, "账号不可用");
            return false;
        }
        if (path.startsWith("/api/admin/") && !"admin".equals(user.getRole())) {
            write(resp, 403, "没有权限");
            return false;
        }
        req.setAttribute("uid", uid);
        req.setAttribute("user", user);
        return true;
    }

    private void write(HttpServletResponse resp, int code, String msg) throws Exception {
        resp.setStatus(200);
        resp.setContentType("application/json;charset=UTF-8");
        resp.getWriter().write("{\"code\":" + code + ",\"msg\":\"" + msg + "\"}");
    }
}
