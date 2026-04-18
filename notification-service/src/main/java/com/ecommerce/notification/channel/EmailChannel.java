package com.ecommerce.notification.channel;

import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.util.Map;
import java.util.UUID;

@Component
public class EmailChannel implements NotificationChannel {

    private final JavaMailSender mailSender;
    private final TemplateEngine templateEngine;
    private final String from;

    public EmailChannel(JavaMailSender mailSender, TemplateEngine templateEngine,
                        @Value("${notification.mail.from}") String from) {
        this.mailSender = mailSender;
        this.templateEngine = templateEngine;
        this.from = from;
    }

    @Override
    public String send(String recipient, String subject, String template, Map<String, Object> variables) throws Exception {
        Context ctx = new Context();
        if (variables != null) variables.forEach(ctx::setVariable);
        String html = templateEngine.process(template, ctx);

        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
        helper.setFrom(from);
        helper.setTo(recipient);
        helper.setSubject(subject);
        helper.setText(html, true);
        mailSender.send(message);

        return "mock_msg_" + UUID.randomUUID();
    }
}
