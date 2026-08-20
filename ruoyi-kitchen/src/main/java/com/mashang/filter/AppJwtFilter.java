package com.mashang.filter;

import com.mashang.domain.entity.AppLoginUser;
import com.mashang.service.AppTokenService;
import com.ruoyi.common.utils.StringUtils;
import jakarta.annotation.Resource;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class AppJwtFilter extends OncePerRequestFilter {
    @Resource
    private AppTokenService appTokenService;

    public static final String APP_HEADER = "App-Authorization";

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String token = request.getHeader(APP_HEADER);

        if (StringUtils.isNotEmpty(token)) {
            if (token.startsWith("Bearer ")) {
                token = token.substring(7);
            }

            AppLoginUser loginUser = appTokenService.getLoginUser(token);

            if (loginUser != null) {
                UsernamePasswordAuthenticationToken authToken =
                        new UsernamePasswordAuthenticationToken(
                                loginUser,
                                null,
                                loginUser.getAuthorities()
                        );

                SecurityContextHolder.getContext().setAuthentication(authToken);

                appTokenService.refreshToken(token);
            }
        }

        filterChain.doFilter(request, response);
    }
}
