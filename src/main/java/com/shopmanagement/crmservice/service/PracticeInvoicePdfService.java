package com.shopmanagement.crmservice.service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.shopmanagement.crmservice.persistence.entity.PracticeInvoiceEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeInvoiceLineEntity;

/**
 * Professional A4 Tax Invoice HTML + OpenPDF. Firm/Bill-To come from live workspace + account with
 * invoice snapshots preferred; empty optional fields are omitted.
 */
@Service
public class PracticeInvoicePdfService {

  private static final Color NAVY = new Color(0x1a, 0x2b, 0x3c);
  private static final Color SLATE = new Color(0x5a, 0x6a, 0x7a);
  private static final Color LINE = new Color(0xd8, 0xe0, 0xe8);
  private static final Color SOFT = new Color(0xf4, 0xf7, 0xfa);

  public byte[] renderPdf(PracticeInvoiceEntity inv, List<PracticeInvoiceLineEntity> lines) {
    return renderPdf(PrintModel.from(inv, lines, Map.of(), Map.of(), List.of()));
  }

  public String renderPrintHtml(PracticeInvoiceEntity inv, List<PracticeInvoiceLineEntity> lines) {
    return renderPrintHtml(PrintModel.from(inv, lines, Map.of(), Map.of(), List.of()));
  }

  public byte[] renderPdf(PrintModel model) {
    try {
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
      PdfWriter.getInstance(doc, out);
      doc.open();

      Font title = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, NAVY);
      Font firmName = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13, NAVY);
      Font bold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, NAVY);
      Font normal = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.DARK_GRAY);
      Font small = FontFactory.getFont(FontFactory.HELVETICA, 8, SLATE);
      Font payable = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, NAVY);

      PdfPTable head = new PdfPTable(new float[] {62f, 38f});
      head.setWidthPercentage(100);
      PdfPCell left = new PdfPCell();
      left.setBorder(0);
      left.addElement(new Paragraph(blankTo(model.firmName, "Tax Invoice"), firmName));
      for (String line : model.firmAddressLines) {
        left.addElement(new Paragraph(line, small));
      }
      if (notBlank(model.firmGstin)) {
        left.addElement(new Paragraph("GSTIN: " + model.firmGstin, bold));
      }
      if (notBlank(model.firmPan)) {
        left.addElement(new Paragraph("PAN: " + model.firmPan, small));
      }
      if (notBlank(model.firmPhone) || notBlank(model.firmEmail)) {
        left.addElement(
            new Paragraph(
                joinNonBlank(" · ", model.firmPhone, model.firmEmail), small));
      }
      PdfPCell right = new PdfPCell();
      right.setBorder(0);
      right.setHorizontalAlignment(Element.ALIGN_RIGHT);
      right.addElement(new Paragraph("TAX INVOICE", title));
      right.addElement(new Paragraph(nullSafe(model.invoiceNumber), bold));
      right.addElement(new Paragraph("Status: " + nullSafe(model.status), small));
      right.addElement(new Paragraph("Date: " + nullSafe(model.invoiceDate), normal));
      if (notBlank(model.dueDate)) {
        right.addElement(new Paragraph("Due: " + model.dueDate, normal));
      }
      if (notBlank(model.fiscalYear)) {
        right.addElement(new Paragraph("FY " + model.fiscalYear, small));
      }
      if (notBlank(model.placeOfSupply) || notBlank(model.supplyType)) {
        right.addElement(
            new Paragraph(
                joinNonBlank(
                    " · ",
                    notBlank(model.supplyType) ? "Supply " + model.supplyType : null,
                    notBlank(model.placeOfSupply) ? "POS " + model.placeOfSupply : null),
                small));
      }
      head.addCell(left);
      head.addCell(right);
      doc.add(head);
      doc.add(new Paragraph(" ", small));

      if (model.hasBillTo()) {
        doc.add(new Paragraph("BILL TO", bold));
        doc.add(new Paragraph(model.clientName, bold));
        for (String line : model.clientAddressLines) {
          doc.add(new Paragraph(line, small));
        }
        if (notBlank(model.clientGstin)) {
          doc.add(new Paragraph("GSTIN: " + model.clientGstin, normal));
        }
        if (notBlank(model.clientPan)) {
          doc.add(new Paragraph("PAN: " + model.clientPan, small));
        }
        if (notBlank(model.clientPhone) || notBlank(model.clientEmail)) {
          doc.add(
              new Paragraph(
                  joinNonBlank(" · ", model.clientPhone, model.clientEmail), small));
        }
        doc.add(new Paragraph(" ", small));
      }

      boolean inter = "INTER".equalsIgnoreCase(model.supplyType);
      PdfPTable table =
          inter
              ? new PdfPTable(new float[] {6, 28, 10, 8, 10, 12, 10, 16})
              : new PdfPTable(new float[] {5, 24, 9, 7, 9, 11, 9, 9, 17});
      table.setWidthPercentage(100);
      if (inter) {
        for (String h :
            List.of("#", "Description", "SAC", "Qty", "Rate", "Taxable", "IGST%", "Amount")) {
          table.addCell(headerCell(h, bold));
        }
      } else {
        for (String h :
            List.of(
                "#", "Description", "SAC", "Qty", "Rate", "Taxable", "CGST%", "SGST%", "Amount")) {
          table.addCell(headerCell(h, bold));
        }
      }
      int i = 1;
      for (LineModel line : model.lines) {
        table.addCell(bodyCell(String.valueOf(i++), normal));
        String desc = nullSafe(line.description);
        if (notBlank(line.lineType)) {
          desc = desc + " (" + line.lineType + ")";
        }
        table.addCell(bodyCell(desc, normal));
        table.addCell(bodyCell(nullSafe(line.sacCode), normal));
        table.addCell(bodyCell(money(line.quantity), normal));
        table.addCell(bodyCell(money(line.unitRate), normal));
        table.addCell(bodyCell(money(line.taxable), normal));
        if (inter) {
          table.addCell(bodyCell(pct(line.gstRate), normal));
        } else {
          BigDecimal half = line.gstRate == null ? BigDecimal.ZERO : line.gstRate.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
          table.addCell(bodyCell(pct(half), normal));
          table.addCell(bodyCell(pct(half), normal));
        }
        table.addCell(bodyCell(money(line.lineTotal), bold));
      }
      doc.add(table);
      doc.add(new Paragraph(" ", small));

      PdfPTable totals = new PdfPTable(new float[] {60f, 40f});
      totals.setWidthPercentage(100);
      PdfPCell words = new PdfPCell();
      words.setBorder(0);
      words.addElement(new Paragraph("Amount in words", bold));
      words.addElement(new Paragraph(model.amountInWords, normal));
      if (notBlank(model.notes)) {
        words.addElement(new Paragraph("Notes: " + model.notes, small));
      }
      PdfPCell moneyCol = new PdfPCell();
      moneyCol.setBorder(0);
      moneyCol.addElement(new Paragraph("Taxable ₹" + money(model.taxable), normal));
      if (model.cgst.compareTo(BigDecimal.ZERO) > 0) {
        moneyCol.addElement(new Paragraph("CGST ₹" + money(model.cgst), normal));
      }
      if (model.sgst.compareTo(BigDecimal.ZERO) > 0) {
        moneyCol.addElement(new Paragraph("SGST ₹" + money(model.sgst), normal));
      }
      if (model.igst.compareTo(BigDecimal.ZERO) > 0) {
        moneyCol.addElement(new Paragraph("IGST ₹" + money(model.igst), normal));
      }
      moneyCol.addElement(new Paragraph("Total ₹" + money(model.total), payable));
      if (model.paid.compareTo(BigDecimal.ZERO) > 0) {
        moneyCol.addElement(new Paragraph("Paid ₹" + money(model.paid), normal));
      }
      if (model.credit.compareTo(BigDecimal.ZERO) > 0) {
        moneyCol.addElement(new Paragraph("Credit notes ₹" + money(model.credit), normal));
      }
      moneyCol.addElement(new Paragraph("Amount payable ₹" + money(model.outstanding), payable));
      totals.addCell(words);
      totals.addCell(moneyCol);
      doc.add(totals);

      if (model.hasPaymentDetails()) {
        doc.add(new Paragraph(" ", small));
        doc.add(new Paragraph("Payment details", bold));
        for (String line : model.paymentDetailLines) {
          doc.add(new Paragraph(line, normal));
        }
      }

      doc.add(new Paragraph(" ", small));
      PdfPTable foot = new PdfPTable(new float[] {60f, 40f});
      foot.setWidthPercentage(100);
      PdfPCell terms = new PdfPCell();
      terms.setBorder(0);
      if (notBlank(model.footerNote)) {
        terms.addElement(new Paragraph(model.footerNote, small));
      } else {
        terms.addElement(
            new Paragraph("This is a computer-generated tax invoice.", small));
      }
      PdfPCell sign = new PdfPCell();
      sign.setBorder(0);
      sign.setHorizontalAlignment(Element.ALIGN_RIGHT);
      sign.addElement(new Paragraph("For " + blankTo(model.firmName, "the Firm"), bold));
      sign.addElement(new Paragraph(" ", small));
      sign.addElement(new Paragraph(" ", small));
      sign.addElement(
          new Paragraph(
              blankTo(model.signatureLabel, "Authorised Signatory"), small));
      foot.addCell(terms);
      foot.addCell(sign);
      doc.add(foot);

      doc.close();
      return out.toByteArray();
    } catch (Exception ex) {
      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "PDF generation failed", ex);
    }
  }

  public String renderPrintHtml(PrintModel model) {
    StringBuilder sb = new StringBuilder();
    boolean inter = "INTER".equalsIgnoreCase(model.supplyType);
    sb.append("<!DOCTYPE html><html lang=\"en\"><head><meta charset=\"utf-8\"/>")
        .append("<title>")
        .append(escape(model.invoiceNumber))
        .append(" — Tax Invoice</title><style>")
        .append(":root{--ink:#1a2b3c;--muted:#5a6a7a;--line:#d8e0e8;--soft:#f4f7fa;--accent:#1f4b6e}")
        .append("*{box-sizing:border-box}")
        .append("body{font-family:'Segoe UI',Helvetica,Arial,sans-serif;margin:0;color:var(--ink);background:#fff}")
        .append(".sheet{max-width:210mm;margin:0 auto;padding:14mm 12mm}")
        .append(".toolbar{margin-bottom:1rem}")
        .append("button{background:var(--accent);color:#fff;border:0;padding:.45rem .9rem;border-radius:4px;cursor:pointer}")
        .append(".head{display:flex;justify-content:space-between;gap:1.5rem;border-bottom:2px solid var(--ink);padding-bottom:.85rem}")
        .append(".firm-name{font-size:1.25rem;font-weight:700;margin:0 0 .25rem}")
        .append(".muted{color:var(--muted);font-size:.85rem;line-height:1.35;margin:.1rem 0}")
        .append(".doc-title{font-size:1.35rem;font-weight:700;letter-spacing:.04em;text-align:right;margin:0}")
        .append(".meta{text-align:right;font-size:.9rem;line-height:1.4}")
        .append(".bill{margin:1rem 0;padding:.75rem .9rem;background:var(--soft);border:1px solid var(--line)}")
        .append(".bill h2{margin:0 0 .35rem;font-size:.75rem;letter-spacing:.08em;color:var(--muted)}")
        .append(".bill .name{font-weight:700;font-size:1rem;margin:0 0 .2rem}")
        .append("table{border-collapse:collapse;width:100%;margin:1rem 0}")
        .append("th,td{border:1px solid var(--line);padding:.4rem .5rem;font-size:.82rem;vertical-align:top}")
        .append("th{background:var(--ink);color:#fff;font-weight:600;text-align:left}")
        .append("td.num,th.num{text-align:right}")
        .append(".totals{display:flex;justify-content:space-between;gap:1.5rem;align-items:flex-start}")
        .append(".payable{font-size:1.15rem;font-weight:700;color:var(--accent);margin-top:.35rem}")
        .append(".paybox,.foot{margin-top:1.1rem;padding-top:.75rem;border-top:1px solid var(--line)}")
        .append(".sign{text-align:right;margin-top:1.5rem}")
        .append("@page{size:A4;margin:12mm}")
        .append("@media print{body{background:#fff}.toolbar{display:none}.sheet{padding:0;max-width:none}}")
        .append("</style></head><body><div class=\"sheet\">");
    sb.append("<div class=\"toolbar\"><button type=\"button\" onclick=\"window.print()\">Print</button></div>");
    sb.append("<header class=\"head\"><div>");
    if (notBlank(model.logoUrl)) {
      sb.append("<img src=\"")
          .append(escape(model.logoUrl))
          .append("\" alt=\"\" style=\"max-height:48px;max-width:160px;margin-bottom:.35rem\"/>");
    }
    sb.append("<p class=\"firm-name\">").append(escape(blankTo(model.firmName, "Tax Invoice"))).append("</p>");
    for (String line : model.firmAddressLines) {
      sb.append("<p class=\"muted\">").append(escape(line)).append("</p>");
    }
    if (notBlank(model.firmGstin)) {
      sb.append("<p><strong>GSTIN:</strong> ").append(escape(model.firmGstin)).append("</p>");
    }
    if (notBlank(model.firmPan)) {
      sb.append("<p class=\"muted\"><strong>PAN:</strong> ").append(escape(model.firmPan)).append("</p>");
    }
    if (notBlank(model.firmPhone) || notBlank(model.firmEmail)) {
      sb.append("<p class=\"muted\">")
          .append(escape(joinNonBlank(" · ", model.firmPhone, model.firmEmail)))
          .append("</p>");
    }
    sb.append("</div><div class=\"meta\">");
    sb.append("<p class=\"doc-title\">TAX INVOICE</p>");
    sb.append("<p><strong>").append(escape(model.invoiceNumber)).append("</strong></p>");
    sb.append("<p class=\"muted\">Status: ").append(escape(model.status)).append("</p>");
    sb.append("<p>Date: ").append(escape(model.invoiceDate)).append("</p>");
    if (notBlank(model.dueDate)) {
      sb.append("<p>Due: ").append(escape(model.dueDate)).append("</p>");
    }
    if (notBlank(model.fiscalYear)) {
      sb.append("<p class=\"muted\">FY ").append(escape(model.fiscalYear)).append("</p>");
    }
    if (notBlank(model.placeOfSupply) || notBlank(model.supplyType)) {
      sb.append("<p class=\"muted\">")
          .append(
              escape(
                  joinNonBlank(
                      " · ",
                      notBlank(model.supplyType) ? "Supply " + model.supplyType : null,
                      notBlank(model.placeOfSupply) ? "POS " + model.placeOfSupply : null)))
          .append("</p>");
    }
    sb.append("</div></header>");

    if (model.hasBillTo()) {
      sb.append("<section class=\"bill\"><h2>BILL TO</h2>");
      sb.append("<p class=\"name\">").append(escape(model.clientName)).append("</p>");
      for (String line : model.clientAddressLines) {
        sb.append("<p class=\"muted\">").append(escape(line)).append("</p>");
      }
      if (notBlank(model.clientGstin)) {
        sb.append("<p><strong>GSTIN:</strong> ").append(escape(model.clientGstin)).append("</p>");
      }
      if (notBlank(model.clientPan)) {
        sb.append("<p class=\"muted\"><strong>PAN:</strong> ").append(escape(model.clientPan)).append("</p>");
      }
      if (notBlank(model.clientPhone) || notBlank(model.clientEmail)) {
        sb.append("<p class=\"muted\">")
            .append(escape(joinNonBlank(" · ", model.clientPhone, model.clientEmail)))
            .append("</p>");
      }
      sb.append("</section>");
    }

    sb.append("<table><thead><tr>")
        .append("<th>#</th><th>Description</th><th>SAC</th><th class=\"num\">Qty</th>")
        .append("<th class=\"num\">Rate</th><th class=\"num\">Taxable</th>");
    if (inter) {
      sb.append("<th class=\"num\">IGST%</th>");
    } else {
      sb.append("<th class=\"num\">CGST%</th><th class=\"num\">SGST%</th>");
    }
    sb.append("<th class=\"num\">Amount</th></tr></thead><tbody>");
    int n = 1;
    for (LineModel line : model.lines) {
      String desc = nullSafe(line.description);
      if (notBlank(line.lineType)) {
        desc = desc + " (" + line.lineType + ")";
      }
      sb.append("<tr><td>")
          .append(n++)
          .append("</td><td>")
          .append(escape(desc))
          .append("</td><td>")
          .append(escape(line.sacCode))
          .append("</td><td class=\"num\">")
          .append(escape(money(line.quantity)))
          .append("</td><td class=\"num\">")
          .append(escape(money(line.unitRate)))
          .append("</td><td class=\"num\">")
          .append(escape(money(line.taxable)))
          .append("</td>");
      if (inter) {
        sb.append("<td class=\"num\">").append(escape(pct(line.gstRate))).append("</td>");
      } else {
        BigDecimal half =
            line.gstRate == null
                ? BigDecimal.ZERO
                : line.gstRate.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
        sb.append("<td class=\"num\">")
            .append(escape(pct(half)))
            .append("</td><td class=\"num\">")
            .append(escape(pct(half)))
            .append("</td>");
      }
      sb.append("<td class=\"num\"><strong>")
          .append(escape(money(line.lineTotal)))
          .append("</strong></td></tr>");
    }
    sb.append("</tbody></table>");

    sb.append("<div class=\"totals\"><div>");
    sb.append("<p><strong>Amount in words</strong></p>");
    sb.append("<p class=\"muted\">").append(escape(model.amountInWords)).append("</p>");
    if (notBlank(model.notes)) {
      sb.append("<p class=\"muted\">Notes: ").append(escape(model.notes)).append("</p>");
    }
    sb.append("</div><div style=\"min-width:14rem;text-align:right\">");
    sb.append("<p>Taxable ₹").append(escape(money(model.taxable))).append("</p>");
    if (model.cgst.compareTo(BigDecimal.ZERO) > 0) {
      sb.append("<p>CGST ₹").append(escape(money(model.cgst))).append("</p>");
    }
    if (model.sgst.compareTo(BigDecimal.ZERO) > 0) {
      sb.append("<p>SGST ₹").append(escape(money(model.sgst))).append("</p>");
    }
    if (model.igst.compareTo(BigDecimal.ZERO) > 0) {
      sb.append("<p>IGST ₹").append(escape(money(model.igst))).append("</p>");
    }
    sb.append("<p><strong>Total ₹").append(escape(money(model.total))).append("</strong></p>");
    if (model.paid.compareTo(BigDecimal.ZERO) > 0) {
      sb.append("<p>Paid ₹").append(escape(money(model.paid))).append("</p>");
    }
    if (model.credit.compareTo(BigDecimal.ZERO) > 0) {
      sb.append("<p>Credit notes ₹").append(escape(money(model.credit))).append("</p>");
    }
    sb.append("<p class=\"payable\">Amount payable ₹")
        .append(escape(money(model.outstanding)))
        .append("</p></div></div>");

    if (model.hasPaymentDetails()) {
      sb.append("<section class=\"paybox\"><h2 style=\"font-size:.85rem;margin:0 0 .35rem\">Payment details</h2>");
      for (String line : model.paymentDetailLines) {
        sb.append("<p class=\"muted\">").append(escape(line)).append("</p>");
      }
      sb.append("</section>");
    }

    sb.append("<footer class=\"foot\"><div style=\"display:flex;justify-content:space-between;gap:1rem\">");
    sb.append("<div><p class=\"muted\">")
        .append(
            escape(
                blankTo(
                    model.footerNote, "This is a computer-generated tax invoice.")))
        .append("</p></div>");
    sb.append("<div class=\"sign\"><p><strong>For ")
        .append(escape(blankTo(model.firmName, "the Firm")))
        .append("</strong></p><p style=\"margin-top:2.2rem\" class=\"muted\">")
        .append(escape(blankTo(model.signatureLabel, "Authorised Signatory")))
        .append("</p></div></div></footer>");
    sb.append("</div></body></html>");
    return sb.toString();
  }

  private static PdfPCell headerCell(String text, Font font) {
    PdfPCell c = new PdfPCell(new Phrase(text, font));
    c.setBackgroundColor(NAVY);
    c.setPadding(5f);
    Font white = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE);
    c.setPhrase(new Phrase(text, white));
    return c;
  }

  private static PdfPCell bodyCell(String text, Font font) {
    PdfPCell c = new PdfPCell(new Phrase(text == null ? "" : text, font));
    c.setPadding(4f);
    return c;
  }

  static String money(BigDecimal v) {
    if (v == null) {
      return "0.00";
    }
    return v.setScale(2, RoundingMode.HALF_UP).toPlainString();
  }

  static String pct(BigDecimal v) {
    if (v == null) {
      return "0";
    }
    return v.stripTrailingZeros().toPlainString();
  }

  static String nullSafe(String s) {
    return s == null ? "" : s;
  }

  static boolean notBlank(String s) {
    return s != null && !s.isBlank();
  }

  static String blankTo(String s, String fallback) {
    return notBlank(s) ? s.trim() : fallback;
  }

  static String joinNonBlank(String sep, String... parts) {
    StringBuilder sb = new StringBuilder();
    if (parts == null) {
      return "";
    }
    for (String p : parts) {
      if (notBlank(p)) {
        if (sb.length() > 0) {
          sb.append(sep);
        }
        sb.append(p.trim());
      }
    }
    return sb.toString();
  }

  static String escape(String s) {
    if (s == null) {
      return "";
    }
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
  }

  /** Indian-style amount in words for invoice face. */
  static String amountInWordsInr(BigDecimal amount) {
    if (amount == null) {
      return "Rupees Zero Only";
    }
    BigDecimal scaled = amount.setScale(2, RoundingMode.HALF_UP);
    long rupees = scaled.longValue();
    int paise = scaled.remainder(BigDecimal.ONE).movePointRight(2).abs().intValue();
    String words = "Rupees " + toWords(rupees);
    if (paise > 0) {
      words = words + " and " + toWords(paise) + " Paise";
    }
    return words + " Only";
  }

  private static String toWords(long n) {
    if (n == 0) {
      return "Zero";
    }
    String[] ones = {
      "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten",
      "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen", "Seventeen", "Eighteen",
      "Nineteen"
    };
    String[] tens = {
      "", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"
    };
    if (n < 0) {
      return "Minus " + toWords(-n);
    }
    StringBuilder sb = new StringBuilder();
    long crore = n / 10000000;
    n %= 10000000;
    long lakh = n / 100000;
    n %= 100000;
    long thousand = n / 1000;
    n %= 1000;
    long hundred = n / 100;
    n %= 100;
    if (crore > 0) {
      sb.append(toWords(crore)).append(" Crore ");
    }
    if (lakh > 0) {
      sb.append(toWords(lakh)).append(" Lakh ");
    }
    if (thousand > 0) {
      sb.append(toWords(thousand)).append(" Thousand ");
    }
    if (hundred > 0) {
      sb.append(ones[(int) hundred]).append(" Hundred ");
    }
    if (n > 0) {
      if (sb.length() > 0) {
        sb.append("");
      }
      if (n < 20) {
        sb.append(ones[(int) n]);
      } else {
        sb.append(tens[(int) n / 10]);
        if (n % 10 > 0) {
          sb.append(" ").append(ones[(int) n % 10]);
        }
      }
    }
    return sb.toString().trim().replaceAll("\\s+", " ");
  }

  public static final class LineModel {
    public String lineType;
    public String description;
    public String sacCode;
    public BigDecimal quantity = BigDecimal.ZERO;
    public BigDecimal unitRate = BigDecimal.ZERO;
    public BigDecimal taxable = BigDecimal.ZERO;
    public BigDecimal gstRate = BigDecimal.ZERO;
    public BigDecimal lineTotal = BigDecimal.ZERO;
  }

  public static final class PrintModel {
    public String firmName;
    public String firmGstin;
    public String firmPan;
    public String firmPhone;
    public String firmEmail;
    public List<String> firmAddressLines = new ArrayList<>();
    public String logoUrl;
    public String invoiceNumber;
    public String status;
    public String invoiceDate;
    public String dueDate;
    public String fiscalYear;
    public String placeOfSupply;
    public String supplyType;
    public String clientName;
    public String clientGstin;
    public String clientPan;
    public String clientPhone;
    public String clientEmail;
    public List<String> clientAddressLines = new ArrayList<>();
    public List<LineModel> lines = new ArrayList<>();
    public BigDecimal taxable = BigDecimal.ZERO;
    public BigDecimal cgst = BigDecimal.ZERO;
    public BigDecimal sgst = BigDecimal.ZERO;
    public BigDecimal igst = BigDecimal.ZERO;
    public BigDecimal total = BigDecimal.ZERO;
    public BigDecimal paid = BigDecimal.ZERO;
    public BigDecimal credit = BigDecimal.ZERO;
    public BigDecimal outstanding = BigDecimal.ZERO;
    public String notes;
    public String amountInWords;
    public List<String> paymentDetailLines = new ArrayList<>();
    public String footerNote;
    public String signatureLabel;

    public boolean hasBillTo() {
      return notBlank(clientName)
          || notBlank(clientGstin)
          || notBlank(clientPan)
          || !clientAddressLines.isEmpty()
          || notBlank(clientPhone)
          || notBlank(clientEmail);
    }

    public boolean hasPaymentDetails() {
      return paymentDetailLines != null && !paymentDetailLines.isEmpty();
    }

    public static PrintModel from(
        PracticeInvoiceEntity inv,
        List<PracticeInvoiceLineEntity> lines,
        Map<String, Object> firm,
        Map<String, Object> billTo,
        List<Map<String, Object>> payments) {
      PrintModel m = new PrintModel();
      Map<String, Object> f = firm == null ? Map.of() : firm;
      Map<String, Object> b = billTo == null ? Map.of() : billTo;
      Map<String, Object> attrs =
          inv.getAttributes() == null ? Map.of() : inv.getAttributes();

      m.firmName =
          first(
              str(attrs.get("firmName")),
              str(f.get("legalName")),
              str(f.get("name")),
              str(f.get("firmName")));
      m.firmGstin = first(inv.getFirmGstin(), str(f.get("firmGstin")), str(f.get("gstin")));
      m.firmPan = first(str(attrs.get("firmPan")), str(f.get("firmPan")), str(f.get("pan")));
      m.firmPhone = first(str(f.get("firmPhone")), str(f.get("phone")));
      m.firmEmail = first(str(f.get("firmEmail")), str(f.get("email")));
      m.logoUrl = first(str(f.get("logoUrl")), str(f.get("logo")));
      m.firmAddressLines = addressLines(f, "firmAddress", "addressLine1", "addressLine2", "city", "state", "pincode");
      if (m.firmAddressLines.isEmpty()) {
        m.firmAddressLines = addressLines(attrs, "firmAddress", "firmAddressLine1", "firmCity", "firmPincode");
      }

      m.invoiceNumber = inv.getInvoiceNumber();
      m.status = inv.getStatus();
      m.invoiceDate = inv.getInvoiceDate() == null ? "" : inv.getInvoiceDate().toString();
      m.dueDate = inv.getDueDate() == null ? "" : inv.getDueDate().toString();
      m.fiscalYear = inv.getFiscalYear();
      m.placeOfSupply = inv.getPlaceOfSupply();
      m.supplyType = inv.getSupplyType();

      m.clientName =
          first(
              str(attrs.get("clientName")),
              str(b.get("name")),
              str(b.get("tradeName")),
              str(b.get("displayName")));
      m.clientGstin = first(inv.getClientGstin(), str(b.get("gstin")));
      m.clientPan = first(str(attrs.get("clientPan")), str(b.get("pan")));
      m.clientPhone = first(str(b.get("phone")), str(attrs.get("clientPhone")));
      m.clientEmail = first(str(b.get("email")), str(attrs.get("clientEmail")));
      m.clientAddressLines = addressLines(b, "billingAddress", "address", "addressLine1", "addressLine2", "city", "state", "pincode");
      if (m.clientAddressLines.isEmpty() && b.get("attributes") instanceof Map<?, ?> ba) {
        @SuppressWarnings("unchecked")
        Map<String, Object> am = (Map<String, Object>) ba;
        m.clientAddressLines =
            addressLines(am, "billingAddress", "address", "addressLine1", "addressLine2", "city", "state", "pincode");
      }
      String statePin =
          joinNonBlank(
              " ",
              first(inv.getClientStateCode(), str(b.get("stateCode"))),
              str(b.get("pincode")));
      if (notBlank(statePin) && m.clientAddressLines.stream().noneMatch(l -> l.contains(statePin))) {
        if (notBlank(str(b.get("stateCode"))) || notBlank(str(b.get("pincode")))) {
          m.clientAddressLines.add(
              joinNonBlank(
                  " — ",
                  notBlank(str(b.get("stateCode"))) ? "State " + str(b.get("stateCode")) : null,
                  str(b.get("pincode"))));
        }
      }

      for (PracticeInvoiceLineEntity line : lines) {
        LineModel lm = new LineModel();
        lm.lineType = line.getLineType();
        lm.description = line.getDescription();
        lm.sacCode = line.getSacCode();
        lm.quantity = nz(line.getQuantity());
        lm.unitRate = nz(line.getUnitRate());
        lm.taxable = nz(line.getTaxableAmount());
        lm.gstRate = nz(line.getGstRatePercent());
        lm.lineTotal = nz(line.getLineTotal());
        m.lines.add(lm);
      }

      m.taxable = nz(inv.getTaxableAmount());
      m.cgst = nz(inv.getCgstAmount());
      m.sgst = nz(inv.getSgstAmount());
      m.igst = nz(inv.getIgstAmount());
      m.total = nz(inv.getTotalAmount());
      m.paid = nz(inv.getPaidAmount());
      m.credit = nz(inv.getCreditNoteAmount());
      m.outstanding = nz(inv.getOutstandingAmount());
      m.notes = inv.getNotes();
      m.amountInWords = amountInWordsInr(m.total);
      m.footerNote = first(str(f.get("invoiceFooter")), str(f.get("terms")));
      m.signatureLabel = first(str(f.get("signatureLabel")), str(f.get("authorisedSignatory")));

      List<String> pay = new ArrayList<>();
      String bankName = first(str(f.get("bankName")), str(f.get("bank")));
      String acctName = str(f.get("bankAccountName"));
      String acctNo = first(str(f.get("bankAccountNumber")), str(f.get("bankAccount")));
      String ifsc = str(f.get("bankIfsc"));
      String upi = str(f.get("bankUpi"));
      if (notBlank(bankName)) {
        pay.add("Bank: " + bankName);
      }
      if (notBlank(acctName)) {
        pay.add("Account name: " + acctName);
      }
      if (notBlank(acctNo)) {
        pay.add("Account no: " + acctNo);
      }
      if (notBlank(ifsc)) {
        pay.add("IFSC: " + ifsc);
      }
      if (notBlank(upi)) {
        pay.add("UPI: " + upi);
      }
      if (payments != null) {
        for (Map<String, Object> p : payments) {
          String receipt = str(p.get("receiptNumber"));
          String amt = p.get("amount") == null ? null : String.valueOf(p.get("amount"));
          String date = str(p.get("paymentDate"));
          String method = str(p.get("method"));
          String ref = str(p.get("reference"));
          String line =
              joinNonBlank(
                  " · ",
                  notBlank(receipt) ? "Receipt " + receipt : null,
                  notBlank(amt) ? "₹" + amt : null,
                  date,
                  method,
                  ref);
          if (notBlank(line)) {
            pay.add(line);
          }
        }
      }
      m.paymentDetailLines = pay;
      return m;
    }

    private static List<String> addressLines(Map<String, Object> src, String... keys) {
      List<String> out = new ArrayList<>();
      if (src == null) {
        return out;
      }
      for (String key : keys) {
        String v = str(src.get(key));
        if (notBlank(v) && !out.contains(v.trim())) {
          out.add(v.trim());
        }
      }
      return out;
    }

    private static String first(String... vals) {
      if (vals == null) {
        return null;
      }
      for (String v : vals) {
        if (notBlank(v)) {
          return v.trim();
        }
      }
      return null;
    }

    private static String str(Object o) {
      return o == null ? null : String.valueOf(o).trim();
    }

    private static BigDecimal nz(BigDecimal v) {
      return v == null ? BigDecimal.ZERO : v;
    }
  }
}
