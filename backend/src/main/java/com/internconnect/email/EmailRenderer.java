package com.internconnect.email;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Renders branded, responsive, table-based HTML (works in Gmail/Outlook) plus a plain-text alternative. */
public final class EmailRenderer {
    private static final Pattern VAR = Pattern.compile("\\{\\{(\\w+)}}");
    private static final String BRAND = "#0B5FFF";
    private static final String INK = "#0F172A";
    private static final String MUTED = "#475569";
    private static final String SURFACE = "#F1F5F9";

    private EmailRenderer() {}

    public record Rendered(String html, String text) {}

    public static String escape(String s) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder(s.length());
        for (char c : s.toCharArray()) {
            switch (c) {
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '&' -> out.append("&amp;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&#39;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }

    static String fill(String template, Map<String, String> vars, boolean html) {
        Matcher m = VAR.matcher(template);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String v = vars.getOrDefault(m.group(1), "");
            m.appendReplacement(sb, Matcher.quoteReplacement(html ? escape(v) : v));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    public static Rendered render(EmailTemplate t, Map<String, String> vars, String appUrl) {
        String heading = fill(t.heading(), vars, true);
        String body = fill(t.body(), vars, true).replace("\n", "<br>");
        String code = vars.get("code");
        String ctaUrl = vars.getOrDefault("ctaUrl", appUrl);

        StringBuilder h = new StringBuilder(2048);
        h.append("<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\">")
         .append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
         .append("<title>").append(heading).append("</title></head>")
         .append("<body style=\"margin:0;padding:0;background:").append(SURFACE).append(";font-family:Arial,Helvetica,sans-serif;color:").append(INK).append("\">")
         .append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"background:").append(SURFACE).append(";padding:24px 12px\"><tr><td align=\"center\">")
         .append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"max-width:560px;background:#FFFFFF;border-radius:12px;overflow:hidden\">")
         .append("<tr><td style=\"background:").append(BRAND).append(";padding:20px 28px;color:#FFFFFF;font-size:20px;font-weight:bold;letter-spacing:.3px\">InternConnect</td></tr>")
         .append("<tr><td style=\"padding:28px\">")
         .append("<h1 style=\"margin:0 0 12px;font-size:22px;line-height:1.3;color:").append(INK).append("\">").append(heading).append("</h1>")
         .append("<p style=\"margin:0 0 20px;font-size:15px;line-height:1.6;color:").append(MUTED).append("\">").append(body).append("</p>");
        if (code != null && !code.isBlank()) {
            h.append("<div style=\"margin:0 0 20px;padding:16px;text-align:center;background:").append(SURFACE)
             .append(";border-radius:8px;font-family:'Courier New',monospace;font-size:32px;font-weight:bold;letter-spacing:8px;color:").append(INK).append("\">")
             .append(escape(code)).append("</div>");
        }
        if (t.ctaLabel() != null && ctaUrl != null && ctaUrl.startsWith("http")) {
            h.append("<a href=\"").append(escape(ctaUrl)).append("\" style=\"display:inline-block;background:").append(BRAND)
             .append(";color:#FFFFFF;text-decoration:none;padding:12px 22px;border-radius:8px;font-size:15px;font-weight:bold\">")
             .append(escape(t.ctaLabel())).append("</a>");
        }
        h.append("</td></tr><tr><td style=\"padding:18px 28px;border-top:1px solid #E2E8F0;font-size:12px;line-height:1.5;color:").append(MUTED).append("\">")
         .append("You received this email because of activity on your InternConnect account. ")
         .append("InternConnect will never ask for your password or verification code.</td></tr>")
         .append("</table></td></tr></table></body></html>");

        StringBuilder text = new StringBuilder();
        text.append(fill(t.heading(), vars, false)).append("\n\n").append(fill(t.body(), vars, false)).append("\n");
        if (code != null && !code.isBlank()) text.append("\nCode: ").append(code).append("\n");
        if (t.ctaLabel() != null && ctaUrl != null) text.append("\n").append(t.ctaLabel()).append(": ").append(ctaUrl).append("\n");
        text.append("\n-- InternConnect");
        return new Rendered(h.toString(), text.toString());
    }
}
