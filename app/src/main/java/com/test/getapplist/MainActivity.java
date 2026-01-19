package com.test.getapplist;

import android.content.ContentValues;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private static final String SELF_PACKAGE_NAME = "com.test.getapplist";
    private ProgressBar progressBar;
    private TextView statusText;
    private ExecutorService executor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // 防止 POI 报错（StAX 工厂）
        System.setProperty("org.apache.poi.javax.xml.stream.XMLInputFactory", "com.fasterxml.aalto.stax.InputFactoryImpl");
        System.setProperty("org.apache.poi.javax.xml.stream.XMLOutputFactory", "com.fasterxml.aalto.stax.OutputFactoryImpl");
        System.setProperty("org.apache.poi.javax.xml.stream.XMLEventFactory", "com.fasterxml.aalto.stax.EventFactoryFactoryImpl");

        executor = Executors.newSingleThreadExecutor();

        Button exportButton = findViewById(R.id.exportButton);
        progressBar = findViewById(R.id.progressBar);
        statusText = findViewById(R.id.statusText);

        exportButton.setOnClickListener(v -> showExportDialog());
    }

    @Override
    protected void onDestroy() {
        if (executor != null && !executor.isShutdown()) {
            executor.shutdown();
        }
        super.onDestroy();
    }

    /**
     * 显示输入项目名称对话框
     */
    private void showExportDialog() {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_input, null);
        EditText input = dialogView.findViewById(R.id.editTextProjectName);
        // 自动获取设备型号并提取最后一段（如 "TECNO CL7" -> "CL7"）
        String deviceModel = Build.MODEL; // 示例结果: "TECNO CL7"
        input.setText(deviceModel.substring(deviceModel.lastIndexOf(' ') + 1)); // 提取"CL7"
        // 将光标移动到文本末尾
        input.setSelection(input.getText().length());

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("输入项目名称")
                .setView(dialogView)
                .setPositiveButton("确定", null)
                .setNegativeButton("取消", null)
                .show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String projectName = input.getText().toString().trim();
            if (projectName.isEmpty()) {
                Toast.makeText(this, "项目名称不能为空", Toast.LENGTH_SHORT).show();
                return;
            }
            dialog.dismiss();
            exportAppList(projectName);
        });

        input.post(() -> {
            input.requestFocus();
            InputMethodManager imm = ContextCompat.getSystemService(this, InputMethodManager.class);
            if (imm != null) {
                imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
            }
        });
    }

    /**
     * 启动导出任务（使用线程池）
     */
    private void exportAppList(String projectName) {
        progressBar.setVisibility(View.VISIBLE);
        progressBar.setProgress(0);
        statusText.setText("正在准备...");

        executor.execute(() -> {
            try {
                List<PackageInfo> packages = getInstalledPackages();
                List<PackageInfo> filteredPackages = new ArrayList<>();
                for (PackageInfo pkg : packages) {
                    if (!SELF_PACKAGE_NAME.equals(pkg.packageName)) {
                        filteredPackages.add(pkg);
                    }
                }

                int total = filteredPackages.size();
                for (int i = 0; i < total; i++) {
                    final int progress = (i * 100) / total;
                    runOnUiThread(() -> progressBar.setProgress(progress));
                    Thread.sleep(5); // 模拟耗时
                }

                boolean success = generateXlsxWithCustomFont(filteredPackages, projectName);

                runOnUiThread(() -> {
                    progressBar.setProgress(100);
                    if (success) {
                        statusText.setText("✅ 导出成功！文件已保存");
                        Toast.makeText(MainActivity.this, "文件已保存至 Downloads", Toast.LENGTH_LONG).show();
                    } else {
                        statusText.setText("❌ 导出失败：未知错误");
                    }
                    // new android.os.Handler(getMainLooper()).postDelayed(() -> progressBar.setVisibility(View.GONE), 3000);
                    progressBar.setVisibility(View.GONE);
                });

            } catch (Exception e) {
                Log.e("Export", "导出失败", e);
                final String msg = e.getMessage();
                runOnUiThread(() -> {
                    statusText.setText("❌ 导出失败：" + (msg != null ? msg : "异常"));
                    progressBar.setProgress(100);
                    new android.os.Handler(getMainLooper()).postDelayed(
                            () -> progressBar.setVisibility(View.GONE), 3000);
                });
            }
        });
    }

    /**
     * 获取英文应用名称（兼容Android 14+，优先返回非本地化标签）
     */
    private String getAppNameInEnglish(PackageManager pm, PackageInfo pkg) {
        ApplicationInfo ai = pkg.applicationInfo;

        // 1. 优先尝试获取非本地化标签（Android官方推荐）
        if (ai.nonLocalizedLabel != null) {
            return ai.nonLocalizedLabel.toString();
        }

        // 2. 从APK资源文件中强制解析英文名
        try {
            Resources res = pm.getResourcesForApplication(ai);
            int labelRes = ai.labelRes;

            if (labelRes != 0) {
                // 强制加载英文资源（values/strings.xml）
                Configuration enConfig = new Configuration();
                enConfig.setLocale(Locale.ENGLISH);
                res.updateConfiguration(enConfig, res.getDisplayMetrics());

                String englishName = res.getString(labelRes);
                if (!englishName.equals(pkg.packageName)) {
                    return englishName;
                }

                // 尝试从默认路径获取（values/strings.xml）
                String defaultName = res.getString(labelRes);
                if (!defaultName.equals(pkg.packageName)) {
                    return defaultName;
                }
            }
        } catch (Exception e) {
            Log.e("APK-Parser", "解析失败: " + pkg.packageName, e);
        }

        // 3. 终极回退方案
        return ai.loadLabel(pm).toString(); // 最后尝试系统语言
    }

    /**
     * 生成带格式的Excel文件并保存到Downloads目录
     */
    private boolean generateXlsxWithCustomFont(List<PackageInfo> packages, String projectName) throws IOException {
        XSSFWorkbook workbook = new XSSFWorkbook();
        try {
            XSSFSheet sheet = workbook.createSheet("RU");
            sheet.setZoom(55);

            // === 1. 创建样式 ===
            // 标题样式1（第一列：左对齐）
            XSSFCellStyle headerStyleLeft = createHeaderStyle(workbook, false);
            // 标题样式2（其他列：居中）
            XSSFCellStyle headerStyleCenter = createHeaderStyle(workbook, true);
            // 内容样式（自动换行+边框）
            XSSFCellStyle contentStyle = createContentStyle(workbook);

            // === 2. 设置标题行 ===
            String[] headers = {
                    "name\nнаименование",
                    "version number\nномер версии",
                    "Package names\nнаименования пакетов",
                    "Source File\nисходный файл"
            };
            XSSFRow headerRow = sheet.createRow(0);
            headerRow.setHeightInPoints(41.15f);

            // 第一列左对齐
            createCell(headerRow, 0, headers[0], headerStyleLeft);
            // 其他列居中
            for (int i = 1; i < headers.length; i++) {
                createCell(headerRow, i, headers[i], headerStyleCenter);
            }

            // === 3. 设置列宽 ===
            setColumnWidths(sheet, new double[]{82.46, 69.28, 69.28, 69.28});

            // === 4. 填充数据（动态行高） ===
            PackageManager pm = getPackageManager();
            for (int i = 0; i < packages.size(); i++) {
                PackageInfo pkg = packages.get(i);
                XSSFRow row = sheet.createRow(i + 1);

                createCell(row, 0, getAppNameInEnglish(pm, pkg), contentStyle);
                createCell(row, 1, pkg.versionName != null ? pkg.versionName : "N/A", contentStyle);
                createCell(row, 2, pkg.packageName, contentStyle);
                createCell(row, 3, pkg.applicationInfo.sourceDir, contentStyle);

                adjustRowHeight(row); // 动态调整行高
            }

            // === 5. 保存文件 ===
            return saveToDownloads(workbook, projectName + getString(R.string.fileName));
        } finally {
            workbook.close();
        }
    }

    // ========== 辅助方法 ========== //

    /**
     * 创建标题样式（可指定是否居中）
     */
    private XSSFCellStyle createHeaderStyle(XSSFWorkbook wb, boolean center) {
        XSSFFont font = wb.createFont();
        font.setFontName("微软雅黑");
        font.setFontHeightInPoints((short) 14);
        font.setBold(true);

        XSSFCellStyle style = wb.createCellStyle();
        style.setFont(font);
        style.setWrapText(true);
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);

        // 根据参数设置对齐方式
        if (center) {
            style.setAlignment(HorizontalAlignment.CENTER);
        } else {
            style.setAlignment(HorizontalAlignment.LEFT);
        }
        return style;
    }

    /**
     * 创建内容样式（自动换行+边框）
     */
    private XSSFCellStyle createContentStyle(XSSFWorkbook wb) {
        XSSFFont font = wb.createFont();
        font.setFontName("微软雅黑");
        font.setFontHeightInPoints((short) 11);

        XSSFCellStyle style = wb.createCellStyle();
        style.setFont(font);
        style.setWrapText(true);
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
        style.setVerticalAlignment(VerticalAlignment.CENTER); // 关键：垂直居中
        return style;
    }

    /**
     * 动态调整行高（基于列宽和字体尺寸计算实际行数）
     */
    private void adjustRowHeight(XSSFRow row) {
        final float LINE_HEIGHT = 15f; // 基础行高（单位：磅）
        float maxLines = 1f; // 必须用float接收结果

        for (Cell cell : row) {
            if (cell.getCellType() != CellType.STRING) continue;

            String text = cell.getStringCellValue();
            if (text == null || text.isEmpty()) continue;

            // 1. 获取列宽（单位：字符数）
            float colWidthChars = row.getSheet().getColumnWidth(cell.getColumnIndex()) / 256f;

            // 2. 计算每行可容纳字符数（微软雅黑11pt≈0.7字符宽度系数）
            float charsPerLine = colWidthChars / 0.7f; // 显式声明float

            // 3. 精准计算行数（处理显式换行符）
            String[] explicitLines = text.split("\r\n");
            for (String line : explicitLines) {
                // 关键修正：所有运算强制使用float，避免隐式double转换
                float lineCount = (float) Math.ceil(line.length() / charsPerLine);
                maxLines = Math.max(maxLines, lineCount * explicitLines.length);
            }
        }

        row.setHeightInPoints(maxLines * LINE_HEIGHT);
    }


    /**
     * 设置列宽（单位：字符宽度）
     */
    private void setColumnWidths(XSSFSheet sheet, double[] widths) {
        for (int i = 0; i < widths.length; i++) {
            sheet.setColumnWidth(i, (int)(widths[i] * 256));
        }
    }

    /**
     * 创建带样式的单元格（确保边框和换行生效）
     */
    private void createCell(XSSFRow row, int col, String value, XSSFCellStyle style) {
        XSSFCell cell = row.createCell(col);
        cell.setCellValue(value != null ? value.replace("\n", "\r\n") : "N/A");
        cell.setCellStyle(style); // 关键！必须显式设置样式
    }

    /**
     * 通过MediaStore保存到Downloads
     */
    private boolean saveToDownloads(XSSFWorkbook workbook, String fileName) throws IOException {
        ContentValues values = new ContentValues();
        values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
        values.put(MediaStore.Downloads.MIME_TYPE, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        values.put(MediaStore.Downloads.IS_PENDING, 1);

        Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
        if (uri == null) throw new IOException("无法创建URI");

        try (OutputStream os = getContentResolver().openOutputStream(uri)) {
            if (os == null) throw new IOException("输出流为空");
            workbook.write(os);
            values.clear();
            values.put(MediaStore.Downloads.IS_PENDING, 0);
            getContentResolver().update(uri, values, null, null);
            return true;
        }
    }

    /**
     * 安全获取已安装应用列表（适配 Android 11+）
     */
    private List<PackageInfo> getInstalledPackages() {
        return getPackageManager().getInstalledPackages(PackageManager.PackageInfoFlags.of(0));
    }
}