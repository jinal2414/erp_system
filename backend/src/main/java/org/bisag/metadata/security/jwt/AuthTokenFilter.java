package org.bisag.metadata.security.jwt;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.bisag.metadata.exceptions.UnauthorizedException;
import org.bisag.metadata.models.User;
import org.bisag.metadata.repository.UserRepository;
import org.bisag.metadata.services.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

public class AuthTokenFilter extends OncePerRequestFilter {

    @Value("${spring.profiles.active}")
    private String activeProfile;

    @Autowired
    private JwtActions jwtActions;

    @Autowired
    UserRepository userRepository;

    @Autowired
    UserService userService;

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response, @NonNull FilterChain filterChain)
            throws ServletException, IOException {

        // Skip authentication for OGC API endpoints (public API)
        String servletPath = request.getServletPath();
        if (servletPath != null && servletPath.startsWith("/ogcapi/")) {
            filterChain.doFilter(request, response);
            return;
        }

        String fpFromRequest = request.getHeader("fp");
        try {
            String token = parseJwt(request);
            // if (token == null) {
            // // No token provided, continue without authentication
            // filterChain.doFilter(request, response);
            // return;
            // }
            var optJwt = jwtActions.validate(token, fpFromRequest);
            if (optJwt.isEmpty()) {
                // Invalid token, continue without authentication (security config will handle
                // authorization)
                // filterChain.doFilter(request, response);
                return;
            }
            Jwt jwt = optJwt.get();
            String username = jwt.subject();
            User user = (User) userService.loadUserByUsername(username);
            matchTimestampWithDb(user, jwt.loginTimestamp());
            setAuthentication(request, user);
            request.setAttribute("user", user);

            // Generate refreshed token and set in response header
            String newToken = userService.refreshJwt(user, fpFromRequest, jwt.loginTimestamp());
            response.setHeader("New-Token", newToken);
        } catch (Exception ex) {
            System.err.println("--- Caught in AuthTokenFilter ---");
            ex.printStackTrace();
            System.err.println("--- x ---");
        } finally {
            filterChain.doFilter(request, response);
        }

    }

    private void setAuthentication(HttpServletRequest request, User user) {
        var auth = new UsernamePasswordAuthenticationToken(user, null,
                user.getAuthorities());
        auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private void matchTimestampWithDb(User user, long timestamp)
            throws UnauthorizedException {
        if (activeProfile.equals("dev")) {
            return;
        }
        if (user.getJwtTimestamp() == null) {
            System.out.println("! M T (null)");
            throw new UnauthorizedException("Invalid token");
        }
        long differenceInMillis = user.getJwtTimestamp() - timestamp;
        if (Math.abs(differenceInMillis) > 2000) {
            System.out.println("! M T");
            throw new UnauthorizedException("Invalid token");
        }
    }

    private String parseJwt(HttpServletRequest request) {
        String headerAuth = request.getHeader("Authorization");
        if (StringUtils.hasText(headerAuth) && headerAuth.startsWith("Bearer ")) {
            return headerAuth.substring(7, headerAuth.length());
        }

        return null;
    }
}
