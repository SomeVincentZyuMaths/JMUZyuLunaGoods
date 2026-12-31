package com.erp.common;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.beans.factory.annotation.Value;
import java.io.IOException;
import java.util.Set;
import java.util.UUID;

// RTM: FR-08, G02, G03, G08
@Component
public class AccessFilter extends OncePerRequestFilter {
    @Value("${spring.profiles.active:inventory}") String role;
    @Value("${luna.trust:}") String trust;
    @Value("${luna.bot:}") String bot;
    private final String session=UUID.randomUUID().toString();
    private boolean privateAccess(HttpServletRequest r,String path){
        String caller=String.valueOf(r.getHeader("X-Service"));
        String key=r.getHeader("X-Luna-Key");
        if(key==null || !key.matches("[0-9a-f]{64}") ||
           !java.util.Arrays.asList(trust.split(",")).contains(caller+":"+key))return false;
        if(caller.equals("gateway")){
            if(!role.equals("inventory"))return true;
            return r.getMethod().equals("GET") || (r.getMethod().equals("POST") &&
                    Set.of("/api/inventory/v1/count","/api/inventory/v1/transfer").contains(path));
        }
        if(!role.equals("inventory"))return false;
        String action=path.substring("/api/inventory/v1/".length());
        return switch(caller){
            case "finance","base" -> r.getMethod().equals("GET") && (action.equals("movements") || action.startsWith("ledger/"));
            case "procurement" -> r.getMethod().equals("POST") && action.equals("inbound");
            case "sales" -> r.getMethod().equals("GET") && action.equals("movements") ||
                    r.getMethod().equals("POST") && Set.of("reserve","release","outbound").contains(action);
            default -> false;
        };
    }
    private boolean browser(HttpServletRequest r,HttpServletResponse res,String path) {
        String host=String.valueOf(r.getHeader("Host"));
        if(!host.matches("(127[.]0[.]0[.]1|localhost)(:[0-9]+)?"))return false;
        String origin=r.getHeader("Origin");
        if(origin!=null && !origin.equals("http://"+host))return false;
        if("cross-site".equals(r.getHeader("Sec-Fetch-Site")))return false;
        if(!path.startsWith("/api/")){
            if(path.equals("/") || path.equals("/index.html"))
                res.addHeader("Set-Cookie","LUNA="+session+"; Path=/; HttpOnly; SameSite=Strict");
            return true;
        }
        if(r.getHeader("Authorization")!=null)
            return !bot.isBlank() && ("Bearer "+bot).equals(r.getHeader("Authorization")) && "GET".equals(r.getMethod()) && path.matches("/api/inventory/v1/(stocks|stock/[A-Za-z0-9_-]+)");
        if(!"GET".equals(r.getMethod()) && !"console".equals(r.getHeader("X-Luna-Client")))return false;
        if(r.getCookies()!=null)for(Cookie c:r.getCookies())
            if(c.getName().equals("LUNA") && session.equals(c.getValue()))return true;
        return false;
    }
    @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain) throws IOException,ServletException {
        String path=req.getRequestURI();
        res.setHeader("X-Content-Type-Options","nosniff");
        res.setHeader("X-Frame-Options","DENY");
        res.setHeader("Cache-Control","no-store");
        boolean ok=path.equals("/health") || ("gateway".equals(role)?browser(req,res,path):
            path.startsWith("/api/"+role+"/v1/") && privateAccess(req,path));
        if(!ok){
            res.setStatus(401);res.setContentType("application/json;charset=UTF-8");
            res.getWriter().print("{\"error\":\"UNAUTHORIZED\",\"message\":\"请刷新本地工作台，重新建立会话\"}");return;
        }
        chain.doFilter(req,res);
    }
}
