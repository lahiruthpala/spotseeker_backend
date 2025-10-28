package com.spotseeker.copliot.config;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.multipart.support.MultipartFilter;

@Configuration
public class MultipartConfig {

    /**
     * Register MultipartFilter with highest precedence to ensure multipart requests
     * are properly wrapped before they reach the security filter chain.
     * This allows file uploads to be accessible in the controller even after
     * passing through JWT authentication filters.
     */
    @Bean
    public FilterRegistrationBean<MultipartFilter> multipartFilterRegistration() {
        FilterRegistrationBean<MultipartFilter> registrationBean = new FilterRegistrationBean<>();
        MultipartFilter multipartFilter = new MultipartFilter();
        registrationBean.setFilter(multipartFilter);
        registrationBean.addUrlPatterns("/*");
        registrationBean.setOrder(0); // Highest precedence - run before security filters
        return registrationBean;
    }
}

