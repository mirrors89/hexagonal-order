package com.example.order.adapter.admin.config

import com.example.support.logging.TraceFilter
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class WebConfig {

    @Bean
    fun traceFilter(): FilterRegistrationBean<TraceFilter> {
        val registration = FilterRegistrationBean(TraceFilter())
        registration.addUrlPatterns("/admin/*")
        registration.order = 1
        return registration
    }
}
