
package com.airline.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.web.servlet.View;

import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.templateresolver.SpringResourceTemplateResolver;
import org.thymeleaf.spring6.view.ThymeleafViewResolver;
import org.thymeleaf.templatemode.TemplateMode;

import java.util.Locale;

@Configuration
public class ThymeleafConfig {

    /**
     * Konfiguracja lokalizacji szablonów HTML.
     */
    @Bean
    public SpringResourceTemplateResolver templateResolver() {

        SpringResourceTemplateResolver resolver =
                new SpringResourceTemplateResolver();

        resolver.setPrefix("classpath:/templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);

        resolver.setCharacterEncoding("UTF-8");
        resolver.setCacheable(false);
        resolver.setCheckExistence(true);
        resolver.setOrder(0);

        return resolver;
    }

    /**
     * Silnik Thymeleaf.
     */
    @Bean
    public SpringTemplateEngine templateEngine(
            SpringResourceTemplateResolver templateResolver) {

        SpringTemplateEngine engine = new SpringTemplateEngine();

        engine.setTemplateResolver(templateResolver);
        engine.setEnableSpringELCompiler(true);

        return engine;
    }

    /**
     * Resolver widoków Thymeleaf.
     */
    @Bean(name = "thymeleafViewResolver")
    @Primary
    public ThymeleafViewResolver thymeleafViewResolver(
            SpringTemplateEngine templateEngine) {

        ThymeleafViewResolver resolver = new ThymeleafViewResolver() {

            @Override
            protected View loadView(String viewName, Locale locale)
                    throws Exception {

                View view = super.loadView(viewName, locale);

                if (view == null) {
                    throw new IllegalStateException(
                            "Brak szablonu classpath:/templates/"
                                    + viewName + ".html. "
                                    + "Plik powinien znajdować się w "
                                    + "src/main/resources/templates/"
                                    + viewName + ".html."
                    );
                }

                return view;
            }
        };

        resolver.setTemplateEngine(templateEngine);
        resolver.setCharacterEncoding("UTF-8");
        resolver.setOrder(0);

        resolver.setForceContentType(true);
        resolver.setContentType("text/html;charset=UTF-8");

        return resolver;
    }
}
