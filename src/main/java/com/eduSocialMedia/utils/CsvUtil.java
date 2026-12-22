package com.eduSocialMedia.utils;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Writes CSV files that Excel opens correctly.
 */
public final class CsvUtil {
  // Without it Excel does not read the file as UTF-8
  private static final String BOM = "\uFEFF";
  private static final String FORMULA_STARTS = "=+-@\t\r";

  private CsvUtil() {
  }

  public static byte[] toCsv(List<List<?>> rows) {
    return rows.stream()
        .map(row -> row.stream().map(CsvUtil::toCell).collect(Collectors.joining(",")))
        .collect(Collectors.joining("\r\n", BOM, "\r\n"))
        .getBytes(StandardCharsets.UTF_8);
  }

  private static String toCell(Object value) {
    if (value == null) {
      return "";
    }
    if (value instanceof Number) {
      return value.toString();
    }
    String text = value.toString();
    // Users choose their names: keep Excel from running one as a formula
    if (!text.isEmpty() && FORMULA_STARTS.indexOf(text.charAt(0)) >= 0) {
      text = "'" + text;
    }
    return "\"" + text.replace("\"", "\"\"") + "\"";
  }
}
