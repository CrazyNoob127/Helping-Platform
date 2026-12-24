package com.helpinghand.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.web.servlet.LocaleResolver;

import java.util.List;
import java.util.Locale;

/**
 * 国际化配置。
 * <p>
 * 1）{@link MessageSource}：读取 {@code i18n/messages_zh_CN.properties} 与 {@code i18n/messages_en.properties}；
 * 2）{@link LocaleResolver}：优先取显式语言参数（{@code ?lang=en-US} / {@code ?lang=en}），
 * 其次取请求头 {@code Accept-Language}，都没有时回退中文。
 * <p>
 * 接口路径与业务逻辑均不改变，仅在原有接口上增加语言选择能力。
 */
@Configuration
public class I18nConfig {

    private static final Locale DEFAULT_LOCALE = Locale.SIMPLIFIED_CHINESE;

    @Bean
    public MessageSource messageSource() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasenames("i18n/messages");
        source.setDefaultEncoding("UTF-8");
        source.setFallbackToSystemLocale(false);
        source.setUseCodeAsDefaultMessage(true);
        return source;
    }

    @Bean
    public LocaleResolver localeResolver() {
        return new RequestLocaleResolver();
    }

    /** 解析 {@code lang} 参数 / {@code Accept-Language} 请求头 */
    public static class RequestLocaleResolver implements LocaleResolver {

        @Override
        public Locale resolveLocale(HttpServletRequest request) {
            String lang = request.getParameter("lang");
            if (isBlank(lang)) {
                lang = request.getHeader("Accept-Language");
            }
            return parse(lang);
        }

        @Override
        public void setLocale(HttpServletRequest request, HttpServletResponse response, Locale locale) {
            // 无状态接口：语言随每次请求自描述，不需要会话级记忆
        }

        private Locale parse(String lang) {
            if (isBlank(lang)) {
                return DEFAULT_LOCALE;
            }
            // 只关心主语言子标签：en / en-US / en_US → 英文；其余一律中文
            String tag = lang.split(",")[0].trim().toLowerCase(Locale.ROOT).replace('_', '-');
            if (tag.startsWith("en")) {
                return Locale.US;
            }
            return DEFAULT_LOCALE;
        }

        private boolean isBlank(String value) {
            return value == null || value.isBlank();
        }
    }

    /** 支持的语言集合，便于后续扩展（如加入繁体） */
    public static final List<Locale> SUPPORTED = List.of(Locale.SIMPLIFIED_CHINESE, Locale.US);
}
