package com.mashang.config;

import com.mashang.filter.AppJwtFilter;
import jakarta.annotation.Resource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class AppSecurityConfig {
    @Resource
    private AppJwtFilter appJwtFilter;

    @Bean
    @Order(1)
    public SecurityFilterChain appSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                .securityMatcher("/msUserUser/**","/msSignUser/**","/msFeedbackUser/**",
                        "/kitchen/banners/**","/kitchen/users/**","/kitchen/reports/**",
                        "/kitchen/conversations/**","/kitchen/feeds/**","/kitchen/groups/**",
                        "/kitchen/notifications/**","/kitchen/notification-preferences/**",
                        "/kitchen/recipes/**","/kitchen/recommendations/**","/kitchen/blacklist/**",
                        "/kitchen/categories","/kitchen/search",
                        "/aiChat/**","/aiImage/**","/aiRag/**")
                        "/kitchen/categories","/kitchen/search","/aiChat/**","/aiImage/**",
                        "/aiImage/log/**","/aiModel/**","/aiRag/**")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/msUserUser/loginByPwd",
                                "/msUserUser/loginByCode",
                                "/msUserUser/register",
                                "/msUserUser/getSmsCode",
                                "/aiChat/stream",
                                "/aiImage/recognize-stream",
                                "/aiRag/ask",
                                "/aiRag/ask-stream"
                        ).permitAll()
                        .anyRequest().authenticated()
                )
                .addFilterBefore(appJwtFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
