package com.internconnect.resume;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Map;

@Service
public class ResumePdfService {
    private static final float MARGIN = 48;
    private static final float BOTTOM = 48;
    private static final float PAGE_WIDTH = PDRectangle.A4.getWidth();
    private static final float MAX_WIDTH = PAGE_WIDTH - (2 * MARGIN);
    private static final List<String[]> SECTION_ORDER = List.of(
            new String[]{"summary", "SUMMARY"},
            new String[]{"education", "EDUCATION"},
            new String[]{"skills", "SKILLS"},
            new String[]{"workExperience", "WORK EXPERIENCE"},
            new String[]{"internships", "INTERNSHIPS"},
            new String[]{"projects", "PROJECTS"},
            new String[]{"certifications", "CERTIFICATIONS"},
            new String[]{"achievements", "ACHIEVEMENTS"},
            new String[]{"languages", "LANGUAGES"}
    );

    public byte[] generatePdf(Resume resume, Map<String, String> sections) throws IOException {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PageWriter writer = new PageWriter(doc, regular, bold);

            writer.write(sanitize(sections.getOrDefault("fullName", resume.getTitle())), bold, 18, 24);
            String contact = String.join(" | ", List.of(
                    sections.getOrDefault("email", ""),
                    sections.getOrDefault("phone", ""),
                    sections.getOrDefault("links", "")
            ).stream().filter(s -> s != null && !s.isBlank()).toList());
            if (!contact.isBlank()) writer.paragraph(sanitize(contact), regular, 9.5f, 14);

            for (String[] pair : SECTION_ORDER) {
                String value = sections.get(pair[0]);
                if (value == null || value.isBlank()) continue;
                writer.heading(pair[1], bold);
                writer.paragraph(sanitize(value), regular, 9.5f, 13);
                writer.space(7);
            }
            writer.close();
            doc.save(baos);
            return baos.toByteArray();
        }
    }

    private String sanitize(String value) {
        if (value == null) return "";
        return value.replaceAll("[^\\x20-\\x7E\\r\\n\\t]", " ")
                .replace('\t', ' ');
    }

    private static final class PageWriter {
        private final PDDocument document;
        private final PDType1Font regular;
        private final PDType1Font bold;
        private PDPageContentStream stream;
        private float y;

        private PageWriter(PDDocument document, PDType1Font regular, PDType1Font bold) throws IOException {
            this.document = document;
            this.regular = regular;
            this.bold = bold;
            newPage();
        }

        private void newPage() throws IOException {
            if (stream != null) stream.close();
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            stream = new PDPageContentStream(document, page);
            y = PDRectangle.A4.getHeight() - MARGIN;
        }

        private void ensureSpace(float needed) throws IOException {
            if (y - needed < BOTTOM) newPage();
        }

        private void write(String text, PDType1Font font, float size, float after) throws IOException {
            ensureSpace(after + size);
            stream.beginText();
            stream.setFont(font, size);
            stream.newLineAtOffset(MARGIN, y);
            stream.showText(text == null ? "" : text);
            stream.endText();
            y -= after;
        }

        private void heading(String text, PDType1Font font) throws IOException {
            ensureSpace(30);
            y -= 4;
            write(text, font, 11, 16);
        }

        private void paragraph(String value, PDType1Font font, float size, float leading) throws IOException {
            for (String rawLine : value.split("\\r?\\n", -1)) {
                String line = rawLine.trim();
                if (line.isEmpty()) {
                    ensureSpace(leading);
                    y -= leading;
                    continue;
                }
                StringBuilder current = new StringBuilder();
                for (String word : line.split("\\s+")) {
                    String candidate = current.isEmpty() ? word : current + " " + word;
                    if (width(candidate, font, size) <= MAX_WIDTH) {
                        current.setLength(0);
                        current.append(candidate);
                        continue;
                    }
                    if (!current.isEmpty()) {
                        write(current.toString(), font, size, leading);
                        current.setLength(0);
                    }
                    if (width(word, font, size) <= MAX_WIDTH) {
                        current.append(word);
                    } else {
                        for (int i = 0; i < word.length(); i++) {
                            String piece = current.toString() + word.charAt(i);
                            if (width(piece, font, size) > MAX_WIDTH && !current.isEmpty()) {
                                write(current.toString(), font, size, leading);
                                current.setLength(0);
                            }
                            current.append(word.charAt(i));
                        }
                    }
                }
                if (!current.isEmpty()) write(current.toString(), font, size, leading);
            }
        }

        private float width(String text, PDType1Font font, float size) throws IOException {
            return font.getStringWidth(text) / 1000f * size;
        }

        private void space(float amount) throws IOException {
            ensureSpace(amount);
            y -= amount;
        }

        private void close() throws IOException {
            if (stream != null) {
                stream.close();
                stream = null;
            }
        }
    }
}
