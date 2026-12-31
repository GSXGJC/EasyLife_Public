package com.gsx.config;

import com.gsx.handler.MyInterceptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import java.nio.file.Path;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    MyInterceptor myInterceptor;
    WebConfig(@Autowired MyInterceptor myInterceptor){
        this.myInterceptor = myInterceptor;
    }

    @Value("${easylife.upload-path:./upload}")
    private String uploadRoot;

    @Value("${easylife.storage-path:./storage}")
    private String storageRoot;

    public void addInterceptors(InterceptorRegistry registry){
        registry.addInterceptor(myInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(
                        "/login",
                        "/register",
                        "/upload/videos/**", "/upload/covers/**",
                        "/storage/videos/**", "/storage/covers/**",
                        "/ws/**",       // WebSocket/SockJS：浏览器带不了 token 头，身份由握手拦截器读 ?token= 校验
                        "/registerMailEnsure",
                        "/user/getUserPublicInfo"
                );
    }

    /** 只映射视频和封面两个成品目录，保留历史投稿的 /upload 地址。 */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registerMedia(registry, "/storage", storageRoot);
        registerMedia(registry, "/upload", uploadRoot);
    }

    private void registerMedia(ResourceHandlerRegistry registry, String prefix, String root) {
        for (String folder : new String[]{"videos", "covers"}) {
            String uri = Path.of(root, folder).toAbsolutePath().normalize().toUri().toString();
            registry.addResourceHandler(prefix + "/" + folder + "/**")
                    .addResourceLocations(uri.endsWith("/") ? uri : uri + "/");
        }
    }

}
