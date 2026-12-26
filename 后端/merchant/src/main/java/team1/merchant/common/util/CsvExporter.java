package team1.merchant.common.util;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;

/**
 * CSV 流式导出工具：UTF-8 BOM、字段转义、防 Excel 公式注入。
 */
public final class CsvExporter {

    private static final byte[] BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    private final Writer writer;

    public CsvExporter(OutputStream out) throws IOException {
        out.write(BOM);
        this.writer = new OutputStreamWriter(out, StandardCharsets.UTF_8);
    }

    public void header(String... columns) throws IOException {
        row(columns);
    }

    public void row(String... values) throws IOException {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                line.append(',');
            }
            line.append(escape(values[i]));
        }
        line.append("\r\n");
        writer.write(line.toString());
    }

    public void flush() throws IOException {
        writer.flush();
    }

    private String escape(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        String text = value;
        char first = text.charAt(0);
        // 以公式字符开头时前置单引号，防止 Excel 把单元格当作公式执行
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            text = "'" + text;
        }
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }
}
