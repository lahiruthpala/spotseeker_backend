package com.spotseeker.copliot.service;

// iText 7 imports
import com.itextpdf.io.font.constants.StandardFonts;
import com.itextpdf.io.image.ImageDataFactory;
import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.AreaBreak;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Image;
import com.itextpdf.layout.element.List;
import com.itextpdf.layout.element.ListItem;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.AreaBreakType;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;
import com.spotseeker.copliot.exception.ResourceNotFoundException;
import com.spotseeker.copliot.model.Partner;
import com.spotseeker.copliot.repository.PartnerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.net.MalformedURLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;

@Service
@RequiredArgsConstructor
@Slf4j
public class PdfGenerationService {

    private final PartnerRepository partnerRepository;

    @Value("${spotseeker.signature.path:}")
    private String spotseekerSignaturePath;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    // Font sizes
    private static final float HEADER_FONT_SIZE = 9f;
    private static final float TITLE_FONT_SIZE = 12f;
    private static final float SECTION_HEADER_FONT_SIZE = 10f;
    private static final float BODY_FONT_SIZE = 9f;
    private static final float SMALL_FONT_SIZE = 8f;

    /**
     * Generate complete partner application MOU as PDF
     */
    public byte[] generatePartnerApplicationPdf(Long userId) {
        Partner partner = partnerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found for user ID: " + userId));

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PdfWriter writer = new PdfWriter(baos);
            PdfDocument pdfDoc = new PdfDocument(writer);
            Document document = new Document(pdfDoc);

            PdfFont boldFont = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD);
            PdfFont normalFont = PdfFontFactory.createFont(StandardFonts.HELVETICA);

            // Build complete MOU
            addHeader(document, boldFont);
            addMouTitle(document, boldFont);
            addMouDate(document, normalFont, partner);
            addRecitals(document, normalFont, boldFont);
            addDefinitions(document, boldFont, normalFont);
            addAppointmentAndServices(document, boldFont, normalFont);
            addResponsibilityOfEventOrganizer(document, boldFont, normalFont);
            addResponsibilityOfSpotseeker(document, boldFont, normalFont);
            addRepresentationsAndWarranties(document, boldFont, normalFont);
            addConsiderationAndPayment(document, boldFont, normalFont);
            addCancellationOfEvent(document, boldFont, normalFont);
            addLimitationOfLiability(document, boldFont, normalFont);
            addIntellectualPropertyRights(document, boldFont, normalFont);
            addBreakdownOfPlatforms(document, boldFont, normalFont);
            addIndemnityAndLiability(document, boldFont, normalFont);
            addTermination(document, boldFont, normalFont);
            addConfidentiality(document, boldFont, normalFont);
            addTaxes(document, boldFont, normalFont);
            addGoverningLaw(document, boldFont, normalFont);
            addBindingEffect(document, boldFont, normalFont);
            addAmendments(document, boldFont, normalFont);
            addCounterparts(document, boldFont, normalFont);
            addSeverability(document, boldFont, normalFont);
            addEntireUnderstanding(document, boldFont, normalFont);

            document.add(new AreaBreak(AreaBreakType.NEXT_PAGE));
            addScheduleOne(document, boldFont, normalFont, partner);

            document.add(new AreaBreak(AreaBreakType.NEXT_PAGE));
            addScheduleTwo(document, boldFont, normalFont, partner);

            document.add(new AreaBreak(AreaBreakType.NEXT_PAGE));
            addSignatures(document, boldFont, normalFont, partner);

            document.close();
            log.info("Successfully generated complete MOU PDF for partner user ID: {}", userId);
            return baos.toByteArray();

        } catch (Exception e) {
            log.error("Failed to generate PDF for partner user ID: {}", userId, e);
            throw new RuntimeException("Failed to generate partner application PDF", e);
        }
    }

    private void addHeader(Document document, PdfFont boldFont) {
        document.add(new Paragraph("Privileged and Confidential")
                .setFont(boldFont).setFontSize(HEADER_FONT_SIZE)
                .setTextAlignment(TextAlignment.RIGHT).setItalic());
        document.add(new Paragraph("\n"));
    }

    private void addMouTitle(Document document, PdfFont boldFont) {
        document.add(new Paragraph("MEMORANDUM OF UNDERSTANDING")
                .setFont(boldFont).setFontSize(TITLE_FONT_SIZE)
                .setTextAlignment(TextAlignment.CENTER).setUnderline());
        document.add(new Paragraph("\n\n"));
    }

    private void addMouDate(Document document, PdfFont normalFont, Partner partner) {
        String date = partner.getSignedAt() != null ? partner.getSignedAt().format(DATE_FORMATTER) : LocalDateTime.now().format(DATE_FORMATTER);

        document.add(new Paragraph("This Memorandum of Understanding (\"MOU\") is entered into on this \"DATE\" (" + date + ") by and between SPOTSEEKER.LK (PVT) LTD, a company incorporated under the laws of Sri Lanka, (hereinafter referred to as \"Spotseeker.lk\", which term shall, unless otherwise inconsistent with the context or intent, be understood to include its successors and permitted assigns);")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));

        document.add(new Paragraph("\nand [] (Hereinafter referred to as the \"Event Organizer\", which term shall, unless otherwise inconsistent with the context or intent, include its successors and permitted assigns).")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));

        document.add(new Paragraph("\nSpotseeker.lk and Event Organizer may be individually referred to as a \"Party\" and collectively as the \"Parties.\"")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));
        document.add(new Paragraph("\n"));
    }

    private void addRecitals(Document document, PdfFont normalFont, PdfFont boldFont) {
        document.add(new Paragraph("Recitals:").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));
        document.add(new Paragraph("\n"));

        String[] recitals = {
                "WHEREAS, Spotseeker.lk is a company specializing in modern and advanced event ticketing services, providing a platform for seamless event ticket booking and related services;",
                "WHEREAS, the Event Organizer is engaged in organizing events in Sri Lanka and seeks an efficient, user-friendly platform for ticket sales and event management;",
                "WHEREAS, both Spotseeker.lk and the Event Organizer wish to collaborate to facilitate streamlined ticketing and enhance attendee experience at the Event;"
        };

        for (int i = 0; i < recitals.length; i++) {
            document.add(new Paragraph("⦁\t" + recitals[i])
                    .setFont(normalFont).setFontSize(BODY_FONT_SIZE)
                    .setTextAlignment(TextAlignment.JUSTIFIED).setMarginBottom(5));
        }

        document.add(new Paragraph("\nNOW, THEREFORE, in consideration of the mutual promises and objectives stated herein, the Parties agree to the terms and conditions outlined in this MOU.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));
        document.add(new Paragraph("\n\n"));
    }

    private void addDefinitions(Document document, PdfFont boldFont, PdfFont normalFont) {
        document.add(new Paragraph("⦁\tDefinitions").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));
        document.add(new Paragraph("\nThe capitalized terms and expressions used in this MOU shall have the meanings defined below, unless the context or meaning indicates otherwise:")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));
        document.add(new Paragraph("\n"));

        String[][] definitions = {
                {"\"Agreement\"", "refers to this Memorandum of Understanding (MOU) and any annexures or amendments mutually agreed upon by the Parties."},
                {"\"Platform\"", "refers to Spotseeker.lk's online ticket booking system and associated services used to facilitate event ticket sales, management, and attendee engagement."},
                {"\"Event(s)\"", "means any organized function, gathering, or performance managed by the Event Organizer for which Spotseeker.lk will provide ticketing and related services under this MOU."},
                {"\"Services\"", "refers to all ticketing, promotional, and event management services provided by Spotseeker.lk, including the issuance of e-tickets, QR codes, and any other support specified in this MOU."},
                {"\"Attendee\"", "means any individual who purchases or holds a ticket to an Event organized by the Event Organizer and facilitated through Spotseeker.lk."},
                {"\"Confidential Information\"", "means any non-public information disclosed by either Party under this MOU, whether written or oral, including but not limited to business plans, technical data, or proprietary information, which is marked or treated as confidential by the disclosing Party."},
                {"\"Losses\"", "refers to any direct or indirect losses, damages, liabilities, claims, or expenses, including legal fees, incurred by either Party as a result of any breach of this MOU or arising from the performance of obligations under this MOU."},
                {"\"Tickets\"", "means the e-tickets and QR codes issued through the Platform for entry into Events, which serve as proof of purchase and grant access to the designated Event."},
                {"\"Intellectual Property Rights\"", "means all rights related to inventions, designs, trademarks, copyrights, and other proprietary rights, whether registered or unregistered, that are owned or licensed by either Party and used in connection with the Services and Events under this MOU."},
                {"\"Term\"", "refers to the period during which this MOU remains in effect."}
        };

        for (String[] def : definitions) {
            Paragraph p = new Paragraph().setFont(normalFont).setFontSize(BODY_FONT_SIZE)
                    .setTextAlignment(TextAlignment.JUSTIFIED).setMarginBottom(6);
            p.add(new Paragraph(def[0]).setFont(boldFont).setFontSize(BODY_FONT_SIZE));
            p.add(" " + def[1]);
            document.add(p);
        }
        document.add(new Paragraph("\n"));
    }

    private void addAppointmentAndServices(Document document, PdfFont boldFont, PdfFont normalFont) {
        document.add(new Paragraph("⦁\tAppointment & Services").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));
        document.add(new Paragraph("\n"));

        document.add(new Paragraph("⦁\tThe Event Organizer hereby appoints Spotseeker.lk to provide the Services as defined herein. Spotseeker.lk agrees to undertake the following:")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));

        document.add(new Paragraph("\n⦁\tFacilitate the booking of Tickets through the Platforms (as defined below). It is clarified that:")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));

        document.add(new Paragraph("\n⦁\tSpotseeker.lk acts solely as a service provider, and the sale of Tickets shall always be concluded between the Event Organizer and the Customer. Consequently, the Tickets issued to Customers shall be on behalf of the Event Organizer.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED).setMarginLeft(20));

        document.add(new Paragraph("\n⦁\tSpotseeker.lk shall not be responsible for booking or selling Tickets through any medium or at any location (including the Venue or any physical points of sale) other than the following Platforms:")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));

        String[] platforms = {
                "Websites owned or controlled by Spotseeker.lk (including any designated website links) accessible via computers or WAP/GPRS-enabled mobile devices;",
                "Mobile applications developed by Spotseeker.lk;",
                "Voice and data channels (including IVRs) facilitated by Spotseeker.lk; and",
                "Any other booking medium that Spotseeker.lk may introduce in the future."
        };

        for (String platform : platforms) {
            document.add(new Paragraph("⦁\t" + platform)
                    .setFont(normalFont).setFontSize(BODY_FONT_SIZE)
                    .setTextAlignment(TextAlignment.JUSTIFIED).setMarginLeft(40));
        }

        document.add(new Paragraph("\n⦁\tThe appointment of Spotseeker.lk is exclusive. Therefore, the Event Organizer shall not directly or indirectly engage any person or entity to provide services similar to those offered by Spotseeker.lk or facilitate the booking/sale of Tickets through any online or remote medium where the Customer does not need to access a physical or offline point of sale to book or purchase a Ticket. However, the Event Organizer is permitted to maintain a physical point of sale for Tickets at their office premises, collect payments, and retain such funds there. Any booking or sale of Tickets must be conducted exclusively through the Spotseeker.lk Platforms as specified in clause 2.1 above.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));
        document.add(new Paragraph("\n"));
    }

    private void addResponsibilityOfEventOrganizer(Document document, PdfFont boldFont, PdfFont normalFont) {
        document.add(new Paragraph("⦁\tResponsibility of Event Organizer:").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));
        document.add(new Paragraph("\n⦁\tThe Event Organizer shall:").setFont(normalFont).setFontSize(BODY_FONT_SIZE));
        document.add(new Paragraph("\n"));

        String[][] responsibilities = {
                {"Notification of Offers:", "Inform Spotseeker.lk of all discounts, promotional schemes, and benefits intended to be offered regarding Tickets at least three (3) days before such offers take effect, granting Spotseeker.lk exclusive rights to present the same offers to Customers through the Platforms."},
                {"Official Ticketing Partner Visibility:", "Acknowledge Spotseeker.lk as the Official Ticketing Partner for the Event by prominently displaying this designation on event tickets and on social media platforms."},
                {"Regulatory Compliance:", "Secure all necessary approvals, permits, licenses, no-objection certificates, and clearances from relevant government authorities as required to legally conduct the Event and utilize the Services, all at its own expense."},
                {"Legal Adherence:", "Adhere to all applicable laws concerning the Event in every respect."},
                {"Notification of Changes:", "Promptly inform Spotseeker.lk if it decides to discontinue or modify any aspect of the Event (including related services or facilities)."},
                {"Customer Safety:", "Ensure the safety of Customers throughout the duration of the Event, implementing necessary measures to achieve this, and accept full responsibility for any loss, damage, or injury incurred by Customers, with no recourse to Spotseeker.lk."},
                {"Timely Communication:", "Immediately notify Spotseeker.lk of any delays, rescheduling, or cancellations of the Event, or any other events, facts, or circumstances that could reasonably lead to such changes."},
                {"Legal Defense:", "Defend, at its own expense, any lawsuits, claims, or actions initiated against Spotseeker.lk in relation to the Services or the Event, considering the resources and effort the Event Organizer would have reasonably invested had such actions been directed against it."},
                {"Information Provision:", "Provide all requested information to Spotseeker.lk and cooperate fully to implement the terms of this MOU."},
                {"Security Arrangements:", "Hire a reputable security firm to ensure adequate external physical security at the Venue on the day of the Event."},
                {"Reimbursement of Damages:", "Compensate for any costs and expenses resulting from loss, damage, or injury to property or personnel (whether owned or contracted) made available by Spotseeker.lk at the Venue for the Event."}
        };

        for (String[] resp : responsibilities) {
            Paragraph p = new Paragraph().setFont(normalFont).setFontSize(BODY_FONT_SIZE)
                    .setTextAlignment(TextAlignment.JUSTIFIED).setMarginBottom(6).setMarginLeft(20);
            p.add(new Paragraph("⦁\t" + resp[0]).setFont(boldFont).setFontSize(BODY_FONT_SIZE));
            p.add(" " + resp[1]);
            document.add(p);
        }

        document.add(new Paragraph("\n⦁\tWithout prejudice to the rights of Spotseeker.lk, the Event Organizer shall promptly notify Spotseeker.lk if it is unable to meet its obligations as outlined above, regardless of whether such inability is attributable to its actions or other circumstances.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));
        document.add(new Paragraph("\n"));
    }

    private void addResponsibilityOfSpotseeker(Document document, PdfFont boldFont, PdfFont normalFont) {
        document.add(new Paragraph("⦁\tResponsibility of Spotseeker.lk:").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));
        document.add(new Paragraph("\n"));

        String[][] responsibilities = {
                {"Marketing Efforts:", "Utilize various marketing strategies to attract an audience to the Event."},
                {"On Site Ticket Management:", "Manage online ticket counters on the day of the Event to facilitate ticket sales."},
                {"Professional Service Delivery:", "Render the Services in a professional and competent manner."},
                {"Sales Monitoring:", "Provide real-time access to sales monitoring."},
                {"Reimbursement of Damages:", "Compensate for the full cost and expenses of any loss, damage, or injury caused to property or personnel (whether owned or contracted) provided by the Event Organizer at the Venue for the purpose of the Event."}
        };

        for (String[] resp : responsibilities) {
            Paragraph p = new Paragraph().setFont(normalFont).setFontSize(BODY_FONT_SIZE)
                    .setTextAlignment(TextAlignment.JUSTIFIED).setMarginBottom(6).setMarginLeft(20);
            p.add(new Paragraph("⦁\t" + resp[0]).setFont(boldFont).setFontSize(BODY_FONT_SIZE));
            p.add(" " + resp[1]);
            document.add(p);
        }
        document.add(new Paragraph("\n"));
    }

    private void addRepresentationsAndWarranties(Document document, PdfFont boldFont, PdfFont normalFont) {
        document.add(new Paragraph("⦁\tRepresentations and Warranties of Parties:").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));
        document.add(new Paragraph("\nEach Party represents and warrants to the other that:")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE));
        document.add(new Paragraph("\n"));

        document.add(new Paragraph("⦁\tIt is duly organized and validly established under the applicable laws, is in good standing, and possesses the full authority and necessary approvals required by law, contract, and its charter documents to enter into this MOU and fulfill its obligations as outlined herein.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED).setMarginLeft(20));

        document.add(new Paragraph("\n⦁\tThe execution and delivery of this MOU, as well as the performance of its obligations under this MOU, have been duly authorized by all necessary corporate or other actions required by each Party. This MOU constitutes a legal, valid, and binding obligation of each Party, enforceable in accordance with its terms.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED).setMarginLeft(20));
        document.add(new Paragraph("\n"));
    }

    private void addConsiderationAndPayment(Document document, PdfFont boldFont, PdfFont normalFont) {
        document.add(new Paragraph("⦁\tConsideration & Payment Terms").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));
        document.add(new Paragraph("\n⦁\tThe consideration payable to Spotseeker.lk for the Services is as follows:")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE));

        document.add(new Paragraph("\n⦁\tCommission Fee: Spotseeker.lk will charge a commission fee, as specified in Schedule 2 of this MOU, calculated as a percentage of the total value of Tickets booked through the Platforms. (\"Commission Fee\");")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED).setMarginLeft(20));

        document.add(new Paragraph("\n[Note: The above commercial terms are exclusive of any applicable taxes.]")
                .setFont(normalFont).setFontSize(SMALL_FONT_SIZE).setMarginLeft(20).setItalic());

        document.add(new Paragraph("\n⦁\tThe following terms shall apply to payments made under this MOU:")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE));

        String[][] paymentTerms = {
                {"Commission Deduction:", "Spotseeker.lk shall deduct the applicable commission fee from all amounts collected for Ticket bookings through the Platforms and will transfer the remaining balance to the Event Organizer's account."},
                {"Cash Requests:", "The Event Organizer may request cash withdrawals by contacting Spotseeker.lk through the provided contact details."},
                {"Regular Payment Procedures:", "On the day of the Event, after clearing the online ticket queue, Spotseeker.lk will send an invoice detailing the total withdrawals made by the Event Organizer and the available balance, which will then be transferred to the Event Organizer's account within 2 business working days."},
                {"Koko pay Payment Procedures:", "All Koko sales will be transferred to the organizer after the event, on the 18th of the same month for events held between the 1st and 15th, and on the 4th of the following month for events held between the 16th and 31st."}
        };

        for (String[] term : paymentTerms) {
            Paragraph p = new Paragraph().setFont(normalFont).setFontSize(BODY_FONT_SIZE)
                    .setTextAlignment(TextAlignment.JUSTIFIED).setMarginBottom(6).setMarginLeft(20);
            p.add(new Paragraph("⦁\t" + term[0]).setFont(boldFont).setFontSize(BODY_FONT_SIZE));
            p.add(" " + term[1]);
            document.add(p);
        }
        document.add(new Paragraph("\n"));
    }

    private void addCancellationOfEvent(Document document, PdfFont boldFont, PdfFont normalFont) {
        document.add(new Paragraph("⦁\tCancellation of Event").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));
        document.add(new Paragraph("\n"));

        document.add(new Paragraph("⦁\tIf the Event is cancelled for any reason (excluding a force majeure event), whether or not attributable to the Event Organizer, or if the Event is not held at the originally publicized time or venue, or if it is delayed beyond the Event Date, or if there are any material changes to the Event that allow Customers to seek refunds for Tickets booked through the Platforms, Spotseeker.lk shall deduct its commission fee from the total amount of sold Tickets and transfer the remaining balance to the Event Organizer. (No cancellation fee will be charged.)")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));

        document.add(new Paragraph("\n⦁\tA data sheet containing only the necessary customer details of those who purchased Tickets for the relevant Event will be provided to the Event Organizer. Customers must request refunds directly from the Event Organizer, not Spotseeker.lk. Upon verification of the customers' purchases, the Event Organizer shall be responsible for processing and transferring the refunds to the respective Customers.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));
        document.add(new Paragraph("\n"));
    }

    private void addLimitationOfLiability(Document document, PdfFont boldFont, PdfFont normalFont) {
        document.add(new Paragraph("⦁\tLimitation of Liability of Spotseeker").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));
        document.add(new Paragraph("\n"));

        String[] clauses = {
                "Spotseeker and its employees, officers, affiliates, directors, shareholders, agents, or subcontractors shall not be liable to any third party for any direct, indirect, incidental, special, punitive, or consequential damages, or for any lost profits, earnings, business opportunities, expenses, or costs arising from or in connection with this MOU, even if advised of the possibility of such damages.",
                "This limitation of liability applies to any damages resulting from errors, omissions, interruptions, defects, delays in operation, nondelivery, or misdelivery of services, and includes damages arising from negligence or any other cause of action.",
                "Spotseeker shall not be held responsible for any obligations or liabilities relating to the accuracy of information provided by the Event Organizer, including but not limited to ticket pricing, service details, or any other charges associated with the event.",
                "Except as expressly stated in this MOU, Spotseeker shall not be responsible for delivery, after-sales service, payment processing, invoicing, customer inquiries, technical support, or any other obligations related to the services, which shall be solely the responsibility of the Event Organizer. The Event Organizer shall bear all expenses and costs associated with these obligations."
        };

        for (String clause : clauses) {
            document.add(new Paragraph("⦁\t" + clause)
                    .setFont(normalFont).setFontSize(BODY_FONT_SIZE)
                    .setTextAlignment(TextAlignment.JUSTIFIED).setMarginBottom(6));
        }
        document.add(new Paragraph("\n"));
    }

    private void addIntellectualPropertyRights(Document document, PdfFont boldFont, PdfFont normalFont) {
        document.add(new Paragraph("⦁\tIntellectual Property Rights").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));
        document.add(new Paragraph("\n"));

        document.add(new Paragraph("⦁\tSubject to Clause 9.2 below, each Party acknowledges and agrees that all copyrights, trademarks, proprietary and/or licensed software, service marks, and trade secrets (collectively referred to as \"Intellectual Property\") of each Party, as they relate to the business activities contemplated under this MOU, shall remain the exclusive property of that respective Party.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));

        document.add(new Paragraph("\n⦁\tA Party shall be allowed to display the name and/or trademark of the other Party, solely for the purposes of advertisements, promotional materials, or collateral related to the Event issued by or on behalf of that Party, and for no other purpose.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));

        document.add(new Paragraph("\n⦁\tEach Party agrees to refrain from any acts of commission or omission that may impair or adversely affect the other Party's rights, ownership, and title to its Intellectual Property, as well as the reputation and goodwill associated with its trademarks, trade names, and corporate names.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));
        document.add(new Paragraph("\n"));
    }

    private void addBreakdownOfPlatforms(Document document, PdfFont boldFont, PdfFont normalFont) {
        document.add(new Paragraph("⦁\tBreakdown of Platforms").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));
        document.add(new Paragraph("\n"));

        document.add(new Paragraph("Any delay or failure in the performance of Spotseeker.lk under this MOU shall be excused and shall not incur liability if such delay or failure is caused by a technical or other failure of any of the Platforms, due to reasons beyond the reasonable anticipation or control of Spotseeker.lk, even after reasonable efforts have been made to prevent, avoid, delay, or mitigate the impact of such occurrences.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));
        document.add(new Paragraph("\n"));
    }

    private void addIndemnityAndLiability(Document document, PdfFont boldFont, PdfFont normalFont) {
        document.add(new Paragraph("⦁\tIndemnity and Liability").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));
        document.add(new Paragraph("\n"));

        document.add(new Paragraph("⦁\tIt is expressly understood that the Platforms serve solely as a medium for the Event Organizer to promote the Event. Any disputes or claims raised by Customers regarding the organization of the Event shall be addressed directly by the Event Organizer, without any involvement or reference to Spotseeker.lk.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));

        document.add(new Paragraph("\n⦁\tIn the event that any suit, claim, or action is initiated against Spotseeker.lk in relation to the Event, such suit, claim, or action shall be defended by the Event Organizer at its own expense, considering the costs and efforts that the Event Organizer would have reasonably incurred as if the suit, claim, or action had been initiated against it.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));

        document.add(new Paragraph("\n⦁\tEach Party agrees to indemnify and hold harmless the other Party from any losses incurred due to any breach of the representations, warranties, and covenants made by that Party. No Party shall be liable for any indirect or remote losses incurred by the other Party.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));

        document.add(new Paragraph("\n⦁\tThis Clause 11 shall survive and continue even after the termination of this MOU.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));
        document.add(new Paragraph("\n"));
    }

    private void addTermination(Document document, PdfFont boldFont, PdfFont normalFont) {
        document.add(new Paragraph("⦁\tTERMINATION OF MOU").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));
        document.add(new Paragraph("\n"));

        document.add(new Paragraph("12.1. The Agreement shall be enforceable as per the aforementioned Effective Date and shall continue to exist in perpetuity. This Agreement shall only be terminated with the written consent of both the Parties except as otherwise mentioned herein the Agreement.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));
        document.add(new Paragraph("\n"));
    }

    private void addConfidentiality(Document document, PdfFont boldFont, PdfFont normalFont) {
        document.add(new Paragraph("⦁\tConfidentiality").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));
        document.add(new Paragraph("\n"));

        document.add(new Paragraph("⦁\tIn connection with this MOU, the Parties may exchange proprietary or confidential information and intellectual property (collectively referred to as \"Confidential Information\"). Each Party agrees that during the term of this MOU, it will:")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));

        document.add(new Paragraph("\n⦁\tOnly disclose Confidential Information to its employees, officers, directors, agents, and contractors (collectively \"Representatives\") on a need-to-know basis. The receiving Party shall ensure that such Representatives are aware of and comply with the obligations of confidentiality prior to any disclosure.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED).setMarginLeft(20));

        document.add(new Paragraph("\n⦁\tNot disclose any Confidential Information to any person other than as permitted under (i), without the prior written consent of the disclosing Party.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED).setMarginLeft(20));

        document.add(new Paragraph("\n⦁\tThe obligations set forth herein shall not apply to any portion of Confidential Information that:")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));

        document.add(new Paragraph("\n⦁\twas publicly known at the time of disclosure or becomes publicly known through no fault of the receiving Party;")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED).setMarginLeft(40));

        document.add(new Paragraph("\n⦁\tis disclosed as required by law, regulation, or by order of a court or other governmental authority.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED).setMarginLeft(40));

        document.add(new Paragraph("\n⦁\tAll customer data collected by Spotseeker shall remain the exclusive property of Spotseeker. The Event Organizer shall have no claim of any right, title, or interest in such customer data. Spotseeker will provide the Event Organizer with access to necessary customer data collected during the booking or sale of tickets for the event for refund purposes only.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));

        document.add(new Paragraph("\n⦁\tThe confidentiality obligations outlined in this clause shall survive the termination of this MOU.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));
        document.add(new Paragraph("\n"));
    }

    private void addTaxes(Document document, PdfFont boldFont, PdfFont normalFont) {
        document.add(new Paragraph("⦁\tTaxes").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));
        document.add(new Paragraph("\n"));

        document.add(new Paragraph("Each Party shall be responsible for the payment of its respective income taxes or any other applicable taxes, as required under the relevant tax laws, based on income derived from the performance of this MOU. If a Party is obligated to deduct tax at source or any other levy/tax, the deducting Party shall provide the other Party with a necessary certificate evidencing such tax deduction.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));

        document.add(new Paragraph("\nIn the event that tax authorities seek to recover any amount, including but not limited to tax, interest, penalties, etc., from Spotseeker.lk due to non-compliance by the Event Organizer regarding the sale of Tickets, Spotseeker.lk reserves the right to deduct an amount equivalent to such demand from any payments owed to the Event Organizer. If there are no pending payments to be made by Spotseeker.lk, the Event Organizer shall immediately reimburse Spotseeker.lk for the demanded amounts (including any associated litigation costs) upon notification from Spotseeker.lk.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));
        document.add(new Paragraph("\n"));
    }

    private void addGoverningLaw(Document document, PdfFont boldFont, PdfFont normalFont) {
        document.add(new Paragraph("⦁\tGoverning Law and Jurisdiction").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));
        document.add(new Paragraph("\n"));

        document.add(new Paragraph("This MOU shall be governed by and construed in accordance with the applicable laws of Sri Lanka. The Courts located in Colombo shall have exclusive jurisdiction to adjudicate all disputes, suits, or proceedings arising in connection with this MOU.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));
        document.add(new Paragraph("\n"));
    }

    private void addBindingEffect(Document document, PdfFont boldFont, PdfFont normalFont) {
        document.add(new Paragraph("⦁\tBinding Effect").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));
        document.add(new Paragraph("\n"));

        document.add(new Paragraph("Notwithstanding any provisions contained herein, this MOU shall be legally binding on the Parties and enforceable against them.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));
        document.add(new Paragraph("\n"));
    }

    private void addAmendments(Document document, PdfFont boldFont, PdfFont normalFont) {
        document.add(new Paragraph("⦁\tAmendments").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));
        document.add(new Paragraph("\n"));

        document.add(new Paragraph("No modifications or amendments to this MOU shall be binding upon the Parties unless made in writing and signed by an authorized representative of each Party. The performance of any part of this MOU shall not be considered a waiver of this requirement.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));
        document.add(new Paragraph("\n"));
    }

    private void addCounterparts(Document document, PdfFont boldFont, PdfFont normalFont) {
        document.add(new Paragraph("⦁\tCounterparts").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));
        document.add(new Paragraph("\n"));

        document.add(new Paragraph("This MOU may be executed in multiple counterparts, each signed by the Parties. All signed copies shall collectively be treated as one single document, with the date of execution of the last counterpart being considered the Signing Date.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));
        document.add(new Paragraph("\n"));
    }

    private void addSeverability(Document document, PdfFont boldFont, PdfFont normalFont) {
        document.add(new Paragraph("⦁\tSeverability").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));
        document.add(new Paragraph("\n"));

        document.add(new Paragraph("If any provision or part thereof of this MOU is determined to be void, unenforceable, or invalid at any time, the remaining provisions shall remain in full effect, as if such voided provision had never been included. The Parties agree that this will not affect the validity or enforceability of the remaining terms of the MOU.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));
        document.add(new Paragraph("\n"));
    }

    private void addEntireUnderstanding(Document document, PdfFont boldFont, PdfFont normalFont) {
        document.add(new Paragraph("⦁\tEntire Understanding and Set Off").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));
        document.add(new Paragraph("\n"));

        document.add(new Paragraph("This MOU contains the complete understanding, agreement, and arrangement between the Parties concerning the subject matter herein. Except as explicitly stated in this MOU, no Party shall be entitled to offset any amounts payable to the other Party under this MOU against any amounts payable by the other Party to it under any other agreement or arrangement. This MOU supersedes all prior agreements made between the Parties.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));
        document.add(new Paragraph("\n\n\n"));
    }

    private void addScheduleOne(Document document, PdfFont boldFont, PdfFont normalFont, Partner partner) {
        document.add(new Paragraph("SCHEDULE 1\nPARTICULARS OF THE EVENT ORGANISER")
                .setFont(boldFont).setFontSize(TITLE_FONT_SIZE)
                .setTextAlignment(TextAlignment.CENTER).setUnderline());
        document.add(new Paragraph("\n\n"));

        document.add(new Paragraph("IF A COMPANY – IF NOT IGNORE")
                .setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE)
                .setTextAlignment(TextAlignment.CENTER));
        document.add(new Paragraph("\n"));

        Table companyTable = new Table(UnitValue.createPercentArray(new float[]{40, 60}))
                .useAllAvailableWidth().setBorder(null);

        addTableRow(companyTable, "Name of company -", safeString(partner.getOrganizationName()), normalFont, boldFont);
        addTableRow(companyTable, "Type of company -", "EVENT ORGANIZATION", normalFont, boldFont);
        addTableRow(companyTable, "Operational office address -", safeString(partner.getRegisteredAddress()), normalFont, boldFont);
        addTableRow(companyTable, "Name of the authorized signatory -", safeString(partner.getOrganizerName()), normalFont, boldFont);
        addTableRow(companyTable, "ID No of the authorized signatory -", safeString(partner.getOrganizerNic()), normalFont, boldFont);

        document.add(companyTable);
        document.add(new Paragraph("\n\n\n"));

        document.add(new Paragraph("Bank Account Details -").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));

        Table bankTable = new Table(UnitValue.createPercentArray(new float[]{40, 60}))
                .useAllAvailableWidth().setBorder(null);

        addTableRow(bankTable, "Bank Name -", safeString(partner.getBankName()), normalFont, boldFont);
        addTableRow(bankTable, "Account Name -", safeString(partner.getAccountHolderName()), normalFont, boldFont);
        addTableRow(bankTable, "Account Number -", safeString(partner.getAccountNumber()), normalFont, boldFont);
        addTableRow(bankTable, "Bank Code -", "", normalFont, boldFont);
        addTableRow(bankTable, "Branch Code -", "", normalFont, boldFont);
        addTableRow(bankTable, "Branch Name -", safeString(partner.getBranch()), normalFont, boldFont);

        document.add(bankTable);
    }

    private void addScheduleTwo(Document document, PdfFont boldFont, PdfFont normalFont, Partner partner) {
        document.add(new Paragraph("SCHEDULE 2\nCOMMERCIAL ARRANGEMENT")
                .setFont(boldFont).setFontSize(TITLE_FONT_SIZE)
                .setTextAlignment(TextAlignment.CENTER).setUnderline());
        document.add(new Paragraph("\n\n"));

        document.add(new Paragraph("⦁\tMOU - AGREEMENT").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));
        document.add(new Paragraph("\n• Valid From 14/10/2025 to 31/12/2025")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setMarginLeft(20));
        document.add(new Paragraph("\n\n"));

        document.add(new Paragraph("⦁\tBelow table applicable as Commission Fee (Subject to Clause 6 of the MOU): YES")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE));
        document.add(new Paragraph("\n"));

        Table feeTable = new Table(UnitValue.createPercentArray(new float[]{70, 30})).useAllAvailableWidth();

        feeTable.addCell(new Cell().add(new Paragraph("E-Commerce Revenue").setFont(boldFont).setFontSize(BODY_FONT_SIZE))
                .setTextAlignment(TextAlignment.CENTER).setBackgroundColor(ColorConstants.LIGHT_GRAY));
        feeTable.addCell(new Cell().add(new Paragraph("RATE").setFont(boldFont).setFontSize(BODY_FONT_SIZE))
                .setTextAlignment(TextAlignment.CENTER).setBackgroundColor(ColorConstants.LIGHT_GRAY));

        feeTable.addCell(new Cell().add(new Paragraph("Total E-Commerce Revenue").setFont(normalFont).setFontSize(BODY_FONT_SIZE)));
        feeTable.addCell(new Cell().add(new Paragraph("5%").setFont(normalFont).setFontSize(BODY_FONT_SIZE))
                .setTextAlignment(TextAlignment.CENTER));

        feeTable.addCell(new Cell().add(new Paragraph("All Features Will Be Given Free For").setFont(normalFont).setFontSize(BODY_FONT_SIZE)));
        feeTable.addCell(new Cell().add(new Paragraph("1 YEAR").setFont(normalFont).setFontSize(BODY_FONT_SIZE))
                .setTextAlignment(TextAlignment.CENTER));

        document.add(feeTable);
        document.add(new Paragraph("\n\n"));

        document.add(new Paragraph("⦁\tExclusivity (if applicable as per Clause 2.4 of MOU): YES")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE));
        document.add(new Paragraph("⦁\tPayment Terms (Subject to Clause 6 of the MOU): YES")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE));
        document.add(new Paragraph("⦁\tNo Cancellation Charge (Subject to Clause 7.1 of the MOU): YES")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE));
        document.add(new Paragraph("\n"));

        document.add(new Paragraph("⦁\tNotices").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));
        document.add(new Paragraph("\nAll notices, requests, demands, or other communications required or permitted under this MOU shall be in English and may be delivered via one of the following methods: in-person delivery or via email (in PDF format), properly addressed as follows:")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));

        document.add(new Paragraph("⦁\tFor Notices to Spotseeker.lk:").setFont(boldFont).setFontSize(BODY_FONT_SIZE).setMarginLeft(20));
        document.add(new Paragraph("Phone: 0761133880").setFont(normalFont).setFontSize(BODY_FONT_SIZE).setMarginLeft(20));
        document.add(new Paragraph("Email: spotseeker.lk@gmail.com").setFont(normalFont).setFontSize(BODY_FONT_SIZE).setMarginLeft(20));

        document.add(new Paragraph("\n⦁\tFor Notices to Event Organizer:").setFont(boldFont).setFontSize(BODY_FONT_SIZE).setMarginLeft(20));
        document.add(new Paragraph("Attention:").setFont(normalFont).setFontSize(BODY_FONT_SIZE).setMarginLeft(20));

        String organizerEmail = safeString(partner.getBusinessEmail());
        document.add(new Paragraph("Email: " + organizerEmail).setFont(normalFont).setFontSize(BODY_FONT_SIZE).setMarginLeft(20));
    }

    private void addSignatures(Document document, PdfFont boldFont, PdfFont normalFont, Partner partner) {
        document.add(new Paragraph("IN WITNESS WHEREOF, the authorized representatives of the Parties hereto have executed this MOU on the date, month, and year first above written.")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE).setTextAlignment(TextAlignment.JUSTIFIED));
        document.add(new Paragraph("\n\n\n"));

        Table signatureTable = new Table(UnitValue.createPercentArray(new float[]{50, 50})).useAllAvailableWidth();

        // Spotseeker signature
        Cell spotSeekerCell = new Cell().setBorder(null).setPaddingRight(20);
        spotSeekerCell.add(new Paragraph("SPOTSEEKER.LK (PVT) LTD").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));
        spotSeekerCell.add(new Paragraph("PMC511056").setFont(normalFont).setFontSize(BODY_FONT_SIZE));
        spotSeekerCell.add(new Paragraph("\n"));

        try {
            if (spotseekerSignaturePath != null && !spotseekerSignaturePath.isEmpty()) {
                Image spotseekerSignature = loadSignatureImage(spotseekerSignaturePath, false);
                if (spotseekerSignature != null) {
                    spotseekerSignature.setWidth(120).setHeight(60);
                    spotSeekerCell.add(spotseekerSignature);
                } else {
                    spotSeekerCell.add(new Paragraph("\n\n"));
                }
            } else {
                spotSeekerCell.add(new Paragraph("\n\n"));
            }
        } catch (Exception e) {
            log.warn("Could not load Spotseeker signature", e);
            spotSeekerCell.add(new Paragraph("\n\n"));
        }

        spotSeekerCell.add(new Paragraph("...........................................")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE));
        spotSeekerCell.add(new Paragraph("Director").setFont(normalFont).setFontSize(BODY_FONT_SIZE));

        // Event Organizer signature
        Cell organizerCell = new Cell().setBorder(null).setPaddingLeft(20);
        organizerCell.add(new Paragraph("EVENT ORGANIZER").setFont(boldFont).setFontSize(SECTION_HEADER_FONT_SIZE));

        String organizerName = safeString(partner.getOrganizationName());
        if (!organizerName.isEmpty()) {
            organizerCell.add(new Paragraph(organizerName).setFont(normalFont).setFontSize(BODY_FONT_SIZE));
        }
        organizerCell.add(new Paragraph("\n"));

        try {
            String partnerSignatureData = partner.getSignatureFile();
            if (partnerSignatureData != null && !partnerSignatureData.isEmpty()) {
                boolean isUrl = partnerSignatureData.startsWith("http://") || partnerSignatureData.startsWith("https://");
                Image partnerSignature = loadSignatureImage(partnerSignatureData, !isUrl);
                if (partnerSignature != null) {
                    partnerSignature.setWidth(120).setHeight(60);
                    organizerCell.add(partnerSignature);
                } else {
                    organizerCell.add(new Paragraph("\n\n"));
                }
            } else {
                organizerCell.add(new Paragraph("\n\n"));
            }
        } catch (Exception e) {
            log.warn("Could not load partner signature", e);
            organizerCell.add(new Paragraph("\n\n"));
        }

        organizerCell.add(new Paragraph("...........................................")
                .setFont(normalFont).setFontSize(BODY_FONT_SIZE));

        String authSignatory = safeString(partner.getOrganizerName());
        if (!authSignatory.isEmpty()) {
            organizerCell.add(new Paragraph(authSignatory).setFont(normalFont).setFontSize(BODY_FONT_SIZE));
        }

        String signedDate = partner.getSignedAt() != null ? partner.getSignedAt().format(DATE_FORMATTER) : "";
        if (!signedDate.isEmpty()) {
            organizerCell.add(new Paragraph("Date: " + signedDate)
                    .setFont(normalFont).setFontSize(SMALL_FONT_SIZE).setMarginTop(5));
        }

        signatureTable.addCell(spotSeekerCell);
        signatureTable.addCell(organizerCell);
        document.add(signatureTable);
    }

    private Image loadSignatureImage(String imageSource, boolean isBase64) throws MalformedURLException {
        try {
            if (isBase64) {
                String base64Data = imageSource;
                if (base64Data.contains(",")) {
                    base64Data = base64Data.split(",")[1];
                }
                byte[] imageBytes = Base64.getDecoder().decode(base64Data);
                return new Image(ImageDataFactory.create(imageBytes));
            } else {
                if (imageSource.startsWith("http://") || imageSource.startsWith("https://")) {
                    return new Image(ImageDataFactory.create(new java.net.URL(imageSource)));
                } else {
                    return new Image(ImageDataFactory.create(imageSource));
                }
            }
        } catch (Exception e) {
            log.error("Error loading signature image: {}", e.getMessage());
            return null;
        }
    }

    private void addTableRow(Table table, String label, String value, PdfFont normalFont, PdfFont boldFont) {
        table.addCell(new Cell().add(new Paragraph(label).setFont(boldFont).setFontSize(BODY_FONT_SIZE))
                .setBorder(null).setPaddingBottom(5));
        table.addCell(new Cell().add(new Paragraph(value).setFont(normalFont).setFontSize(BODY_FONT_SIZE))
                .setBorder(null).setPaddingBottom(5));
    }

    private String safeString(Object value) {
        if (value == null) {
            return "";
        }
        return value.toString().trim();
    }
}