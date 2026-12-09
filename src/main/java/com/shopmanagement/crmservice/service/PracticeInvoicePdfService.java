package com.shopmanagement.crmservice.service;

import java.io.ByteArrayOutputStream;
import java.util.List;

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
import com.shopmanagement.crmservice.persistence.entity.PracticeInvoiceEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeInvoiceLineEntity;

@Service
public class PracticeInvoicePdfService {

  public byte[] renderPdf(PracticeInvoiceEntity inv, List<PracticeInvoiceLineEntity> lines) {
    try {
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      Document doc = new Document();
      PdfWriter.getInstance(doc, out);
      doc.open();
      Font title = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
      Font normal = FontFactory.getFont(FontFactory.HELVETICA, 10);
      Font bold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);

      doc.add(new Paragraph("Tax Invoice — Practice Services", title));
      doc.add(new Paragraph(nullSafe(inv.getInvoiceNumber()) + "  ·  " + nullSafe(inv.getStatus()), bold));
      doc.add(
          new Paragraph(
              "Date: "
                  + inv.getInvoiceDate()
                  + "  ·  Due: "
                  + (inv.getDueDate() == null ? "—" : inv.getDueDate())
                  + "  ·  FY "
                  + nullSafe(inv.getFiscalYear()),
              normal));
      doc.add(
          new Paragraph(
              "Supply: "
                  + nullSafe(inv.getSupplyType())
                  + "  ·  POS "
                  + nullSafe(inv.getPlaceOfSupply())
                  + "  ·  Firm "
                  + nullSafe(inv.getFirmStateCode())
                  + " / Client "
                  + nullSafe(inv.getClientStateCode()),
              normal));
      doc.add(new Paragraph(" ", normal));

      PdfPTable table = new PdfPTable(7);
      table.setWidthPercentage(100);
      table.addCell(header("Type", bold));
      table.addCell(header("Description", bold));
      table.addCell(header("SAC", bold));
      table.addCell(header("Qty", bold));
      table.addCell(header("Rate", bold));
      table.addCell(header("Taxable", bold));
      table.addCell(header("Total", bold));
      for (PracticeInvoiceLineEntity line : lines) {
        table.addCell(cell(nullSafe(line.getLineType()), normal));
        table.addCell(cell(nullSafe(line.getDescription()), normal));
        table.addCell(cell(nullSafe(line.getSacCode()), normal));
        table.addCell(cell(String.valueOf(line.getQuantity()), normal));
        table.addCell(cell(String.valueOf(line.getUnitRate()), normal));
        table.addCell(cell(String.valueOf(line.getTaxableAmount()), normal));
        table.addCell(cell(String.valueOf(line.getLineTotal()), normal));
      }
      doc.add(table);
      doc.add(new Paragraph(" ", normal));
      doc.add(new Paragraph("Taxable: ₹" + inv.getTaxableAmount(), normal));
      doc.add(new Paragraph("CGST: ₹" + inv.getCgstAmount() + "  SGST: ₹" + inv.getSgstAmount() + "  IGST: ₹" + inv.getIgstAmount(), normal));
      doc.add(new Paragraph("Total: ₹" + inv.getTotalAmount(), bold));
      doc.add(new Paragraph("Paid: ₹" + inv.getPaidAmount() + "  Credit notes: ₹" + inv.getCreditNoteAmount() + "  Outstanding: ₹" + inv.getOutstandingAmount(), bold));
      if (inv.getNotes() != null && !inv.getNotes().isBlank()) {
        doc.add(new Paragraph("Notes: " + inv.getNotes(), normal));
      }
      doc.close();
      return out.toByteArray();
    } catch (Exception ex) {
      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "PDF generation failed", ex);
    }
  }

  public String renderPrintHtml(PracticeInvoiceEntity inv, List<PracticeInvoiceLineEntity> lines) {
    StringBuilder sb = new StringBuilder();
    sb.append("<!DOCTYPE html><html><head><meta charset=\"utf-8\"/><title>")
        .append(escape(inv.getInvoiceNumber()))
        .append("</title><style>")
        .append("body{font-family:Segoe UI,Helvetica,Arial,sans-serif;margin:2rem;color:#111}")
        .append("table{border-collapse:collapse;width:100%;margin:.75rem 0}")
        .append("th,td{border:1px solid #ccc;padding:.4rem .55rem;text-align:left;font-size:.9rem}")
        .append(".meta{color:#444}@media print{button{display:none}}")
        .append("</style></head><body>");
    sb.append("<button onclick=\"window.print()\">Print</button>");
    sb.append("<h1>Tax Invoice — Practice Services</h1>");
    sb.append("<p class=\"meta\">")
        .append(escape(inv.getInvoiceNumber()))
        .append(" · ")
        .append(escape(inv.getStatus()))
        .append(" · ")
        .append(inv.getInvoiceDate())
        .append("</p>");
    sb.append("<table><thead><tr><th>Type</th><th>Description</th><th>SAC</th><th>Qty</th><th>Rate</th><th>Taxable</th><th>Total</th></tr></thead><tbody>");
    for (PracticeInvoiceLineEntity line : lines) {
      sb.append("<tr><td>")
          .append(escape(line.getLineType()))
          .append("</td><td>")
          .append(escape(line.getDescription()))
          .append("</td><td>")
          .append(escape(line.getSacCode()))
          .append("</td><td>")
          .append(line.getQuantity())
          .append("</td><td>")
          .append(line.getUnitRate())
          .append("</td><td>")
          .append(line.getTaxableAmount())
          .append("</td><td>")
          .append(line.getLineTotal())
          .append("</td></tr>");
    }
    sb.append("</tbody></table>");
    sb.append("<p>CGST ₹")
        .append(inv.getCgstAmount())
        .append(" · SGST ₹")
        .append(inv.getSgstAmount())
        .append(" · IGST ₹")
        .append(inv.getIgstAmount())
        .append("</p>");
    sb.append("<p><strong>Total ₹")
        .append(inv.getTotalAmount())
        .append(" · Outstanding ₹")
        .append(inv.getOutstandingAmount())
        .append("</strong></p></body></html>");
    return sb.toString();
  }

  private static PdfPCell header(String text, Font font) {
    PdfPCell c = new PdfPCell(new Paragraph(text, font));
    return c;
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
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
  }
}
