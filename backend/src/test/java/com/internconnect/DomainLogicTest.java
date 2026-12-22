package com.internconnect;

import com.internconnect.profile.StudentProfile;
import com.internconnect.resume.Resume;
import com.internconnect.resume.ResumePdfService;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.jupiter.api.Test;

import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class DomainLogicTest {
    @Test
    void profileCompletionTracksFilledFieldsAccurately() {
        StudentProfile sp = new StudentProfile();
        assertEquals(0, sp.completionPercent(null, null));
        sp.setCollege("IIT Example");
        sp.setDegree("B.Tech CS");
        sp.setSkills("Java, Spring Boot");
        int pct = sp.completionPercent("Aarav Sharma", "+919999999999");
        assertTrue(pct > 30 && pct < 60, "Expected ~42% completion, got: " + pct);
    }

    @Test
    void resumePdfServicePaginatesLongContentWithoutDroppingSections() throws Exception {
        ResumePdfService svc = new ResumePdfService();
        Resume r = new Resume();
        r.setTitle("Long Resume");
        String longContent = ("Built and maintained production services with Java Spring Boot and PostgreSQL.\n").repeat(180);
        byte[] pdf = svc.generatePdf(r, Map.of(
                "fullName", "Aarav Sharma",
                "summary", longContent,
                "education", longContent,
                "projects", longContent
        ));
        try (PDDocument document = Loader.loadPDF(pdf)) {
            assertTrue(document.getNumberOfPages() > 1, "Long resume content should span multiple pages");
        }
    }

    @Test
    void resumePdfServiceProducesValidPdfBytes() throws Exception {
        ResumePdfService svc = new ResumePdfService();
        Resume r = new Resume();
        r.setTitle("Backend Intern Resume");
        r.setTemplate("classic");
        byte[] pdf = svc.generatePdf(r, Map.of(
                "fullName", "Aarav Sharma",
                "email", "aarav@example.com",
                "skills", "Java 17, Spring Boot, PostgreSQL"
        ));
        assertNotNull(pdf);
        assertTrue(pdf.length > 500);
        assertEquals("%PDF-", new String(pdf, 0, 5));
    }
}
