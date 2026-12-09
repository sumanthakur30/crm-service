package com.shopmanagement.crmservice.service;

import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.shopmanagement.crmservice.persistence.entity.PracticeProposalEntity;

/** Print-ready / PDF engagement letter + proposal schedule (OpenPDF, same stack as quotations). */
@Service
public class PracticeProposalPdfService {

  public byte[] renderPdf(PracticeProposalEntity p) {
    try {
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      Document doc = new Document();
      PdfWriter.getInstance(doc, out);
      doc.open();

      Font title = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
      Font normal = FontFactory.getFont(FontFactory.HELVETICA, 10);
      Font bold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);

      doc.add(new Paragraph("Practice engagement proposal", title));
      doc.add(new Paragraph(" ", normal));
      doc.add(
          new Paragraph(
              p.getProposalNumber()
                  + "  ·  v"
                  + p.getVersionNo()
                  + "  ·  "
                  + nullSafe(p.getStatus()),
              bold));
      doc.add(new Paragraph(nullSafe(p.getTitle()), normal));
      doc.add(
          new Paragraph(
              "Valid until: "
                  + (p.getValidUntil() == null ? "—" : p.getValidUntil().toString())
                  + "  ·  Currency: "
                  + nullSafe(p.getCurrency()),
              normal));
      doc.add(new Paragraph(" ", normal));

      if (p.getEngagementLetter() != null && !p.getEngagementLetter().isBlank()) {
        doc.add(new Paragraph("Engagement letter", bold));
        for (String line : p.getEngagementLetter().split("\\R")) {
          doc.add(new Paragraph(line, normal));
        }
        doc.add(new Paragraph(" ", normal));
      }

      doc.add(new Paragraph("Service schedule", bold));
      PdfPTable table = new PdfPTable(4);
      table.setWidthPercentage(100);
      table.addCell(header("Service", bold));
      table.addCell(header("Fee", bold));
      table.addCell(header("Frequency", bold));
      table.addCell(header("Retainership", bold));

      List<Map<String, Object>> lines = p.getLinesJson() == null ? List.of() : p.getLinesJson();
      for (Map<String, Object> line : lines) {
        String name =
            String.valueOf(
                line.getOrDefault(
                    "serviceName", line.getOrDefault("name", "")));
        table.addCell(cell(name, normal));
        table.addCell(cell(String.valueOf(line.getOrDefault("feeAmount", "")), normal));
        table.addCell(cell(String.valueOf(line.getOrDefault("feeFrequency", "")), normal));
        table.addCell(cell(String.valueOf(line.getOrDefault("retainership", false)), normal));
      }
      doc.add(table);
      doc.add(new Paragraph(" ", normal));
      doc.add(new Paragraph("Fee total: ₹" + p.getFeeTotal(), bold));

      if (p.getTerms() != null && !p.getTerms().isBlank()) {
        doc.add(new Paragraph(" ", normal));
        doc.add(new Paragraph("Terms", bold));
        doc.add(new Paragraph(p.getTerms(), normal));
      }

      doc.close();
      return out.toByteArray();
    } catch (Exception ex) {
      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "PDF generation failed", ex);
    }
  }

  public String renderPrintHtml(PracticeProposalEntity p) {
    StringBuilder sb = new StringBuilder();
    sb.append("<!DOCTYPE html><html><head><meta charset=\"utf-8\"/><title>")
        .append(escape(p.getProposalNumber()))
        .append("</title><style>")
        .append("body{font-family:Segoe UI,Helvetica,Arial,sans-serif;margin:2rem;color:#111}")
        .append("h1{font-size:1.4rem;margin:0 0 .5rem}h2{font-size:1.1rem;margin:1.25rem 0 .5rem}")
        .append("table{border-collapse:collapse;width:100%;margin:.75rem 0}")
        .append("th,td{border:1px solid #ccc;padding:.4rem .55rem;text-align:left;font-size:.9rem}")
        .append(".meta{color:#444;margin-bottom:1rem}pre{white-space:pre-wrap;font-family:inherit}")
        .append("@media print{button{display:none}}")
        .append("</style></head><body>");
    sb.append("<button onclick=\"window.print()\">Print</button>");
    sb.append("<h1>Practice engagement proposal</h1>");
    sb.append("<p class=\"meta\">")
        .append(escape(p.getProposalNumber()))
        .append(" · v")
        .append(p.getVersionNo())
        .append(" · ")
        .append(escape(p.getStatus()))
        .append("</p>");
    sb.append("<p><strong>").append(escape(p.getTitle())).append("</strong></p>");
    if (p.getEngagementLetter() != null) {
      sb.append("<h2>Engagement letter</h2><pre>")
          .append(escape(p.getEngagementLetter()))
          .append("</pre>");
    }
    sb.append("<h2>Service schedule</h2><table><thead><tr>")
        .append("<th>Service</th><th>Fee</th><th>Frequency</th><th>Retainership</th>")
        .append("</tr></thead><tbody>");
    List<Map<String, Object>> lines = p.getLinesJson() == null ? List.of() : p.getLinesJson();
    for (Map<String, Object> line : lines) {
      String name =
          String.valueOf(line.getOrDefault("serviceName", line.getOrDefault("name", "")));
      sb.append("<tr><td>")
          .append(escape(name))
          .append("</td><td>")
          .append(escape(String.valueOf(line.getOrDefault("feeAmount", ""))))
          .append("</td><td>")
          .append(escape(String.valueOf(line.getOrDefault("feeFrequency", ""))))
          .append("</td><td>")
          .append(escape(String.valueOf(line.getOrDefault("retainership", false))))
          .append("</td></tr>");
    }
    sb.append("</tbody></table>");
    sb.append("<p><strong>Fee total:</strong> ₹").append(escape(String.valueOf(p.getFeeTotal()))).append("</p>");
    if (p.getTerms() != null && !p.getTerms().isBlank()) {
      sb.append("<h2>Terms</h2><pre>").append(escape(p.getTerms())).append("</pre>");
    }
    sb.append("</body></html>");
    return sb.toString();
  }

  private static PdfPCell header(String text, Font font) {
    PdfPCell cell = new PdfPCell(new Paragraph(text, font));
    return cell;
  }

  private static PdfPCell cell(String text, Font font) {
    return new PdfPCell(new Paragraph(text == null ? "" : text, font));
  }

  private static String nullSafe(String s) {
    return s == null ? "" : s;
  }

  private static String escape(String s) {
    if (s == null) {
      return "";
    }
    return s.replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;");
  }
}
