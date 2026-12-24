package org.bisag.metadata.security.filters;

import java.io.IOException;

import java.util.Collections;

import org.springframework.lang.NonNull;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.security.web.authentication.preauth.PreAuthenticatedAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class AuthHeaderFilter extends OncePerRequestFilter {

    private static final String ALLOW_GIS = "%?Y?_TYqc2QM7^p4t#>c";

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response, @NonNull FilterChain filterChain)
            throws ServletException, IOException {

        String servletPath = request.getServletPath();
        String gisHeader = request.getHeader("allow-gis");

        if (servletPath.startsWith("/gis/") && ALLOW_GIS.equals(gisHeader)) {
            var auth = new PreAuthenticatedAuthenticationToken("auth-by-header", gisHeader,
                    Collections.singletonList(new SimpleGrantedAuthority("ROLE_GIS")));
            auth.setAuthenticated(true);
            auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(auth);
            // Continue filter chain instead of forwarding to preserve security context
            filterChain.doFilter(request, response);
            return;
        }

        filterChain.doFilter(request, response);
    }

}
