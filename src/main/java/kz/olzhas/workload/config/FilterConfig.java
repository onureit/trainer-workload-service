package kz.olzhas.workload.config;

import kz.olzhas.workload.web.filter.RestCallLoggingFilter;
import kz.olzhas.workload.web.filter.TransactionIdFilter;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

@Configuration
public class FilterConfig {

    @Bean
    public FilterRegistrationBean<TransactionIdFilter> transactionIdFilter() {
        FilterRegistrationBean<TransactionIdFilter> registration =
                new FilterRegistrationBean<>(new TransactionIdFilter());
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);

        return registration;
    }

    @Bean
    public FilterRegistrationBean<RestCallLoggingFilter> restCallLoggingFilter() {
        FilterRegistrationBean<RestCallLoggingFilter> registration =
                new FilterRegistrationBean<>(new RestCallLoggingFilter());
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 1);

        return registration;
    }
}
