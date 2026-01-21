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
import android.provider.MediaStore;
import android.util.Log;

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
import java.util.List;
import java.util.Locale;

/**
 * Excel导出工具类
 * 负责将应用列表导出为Excel文件
 */
public class ExcelExporter {
    private static final String TAG = "ExcelExporter";
    private static final float LINE_HEIGHT = 15f;
    private static final float CHAR_WIDTH_COEFFICIENT = 0.7f;
    
    private final Context context;
    private final PackageManager packageManager;
    
    /**
     * 进度回调接口
     */
    public interface ProgressCallback {
        void onProgress(int progress, String message);
    }
    
    public ExcelExporter(Context context) {
        this.context = context;
        this.packageManager = context.getPackageManager();
    }
    
    /**
     * 生成Excel文件并保存到Downloads目录
     * 
     * @param packages 应用包信息列表
     * @param projectName 项目名称
     * @param fileNameSuffix 文件名后缀（从资源文件获取）
     * @return 是否成功
     */
    public boolean exportToExcel(List<PackageInfo> packages, String projectName, String fileNameSuffix) {
        return exportToExcel(packages, projectName, fileNameSuffix, null);
    }
    
    /**
     * 生成Excel文件并保存到Downloads目录（带进度回调）
     * 
     * @param packages 应用包信息列表
     * @param projectName 项目名称
     * @param fileNameSuffix 文件名后缀（从资源文件获取）
     * @param callback 进度回调
     * @return 是否成功
     */
    public boolean exportToExcel(List<PackageInfo> packages, String projectName, String fileNameSuffix, ProgressCallback callback) {
        XSSFWorkbook workbook = new XSSFWorkbook();
        try {
            if (callback != null) {
                callback.onProgress(20, "正在创建工作表...");
            }
            
            XSSFSheet sheet = workbook.createSheet("RU");
            sheet.setZoom(55);
            
            // 创建样式
            if (callback != null) {
                callback.onProgress(30, "正在创建样式...");
            }
            XSSFCellStyle headerStyleLeft = createHeaderStyle(workbook, false);
            XSSFCellStyle headerStyleCenter = createHeaderStyle(workbook, true);
            XSSFCellStyle contentStyle = createContentStyle(workbook);
            
            // 设置标题行
            if (callback != null) {
                callback.onProgress(40, "正在设置表头...");
            }
            setupHeaderRow(sheet, headerStyleLeft, headerStyleCenter);
            
            // 设置列宽
            setColumnWidths(sheet, new double[]{82.46, 69.28, 69.28, 69.28});
            
            // 填充数据
            if (callback != null) {
                callback.onProgress(50, "正在填充数据...");
            }
            fillDataRows(sheet, packages, contentStyle, callback);
            
            // 保存文件
            if (callback != null) {
                callback.onProgress(90, "正在保存文件...");
            }
            String fileName = projectName + fileNameSuffix;
            boolean result = saveToDownloads(workbook, fileName);
            
            if (callback != null && result) {
                callback.onProgress(100, "导出完成");
            }
            
            return result;
        } catch (Exception e) {
            Log.e(TAG, "导出Excel失败", e);
            return false;
        } finally {
            try {
                workbook.close();
            } catch (IOException e) {
                Log.e(TAG, "关闭工作簿失败", e);
            }
        }
    }
    
    /**
     * 设置标题行
     */
    private void setupHeaderRow(XSSFSheet sheet, XSSFCellStyle headerStyleLeft, XSSFCellStyle headerStyleCenter) {
        String[] headers = {
                "name\nнаименование",
                "version number\nномер версии",
                "Package names\nнаименования пакетов",
                "Source File\nисходный файл"
        };
        
        XSSFRow headerRow = sheet.createRow(0);
        headerRow.setHeightInPoints(41.15f);
        
        createCell(headerRow, 0, headers[0], headerStyleLeft);
        for (int i = 1; i < headers.length; i++) {
            createCell(headerRow, i, headers[i], headerStyleCenter);
        }
    }
    
    /**
     * 填充数据行
     */
    private void fillDataRows(XSSFSheet sheet, List<PackageInfo> packages, XSSFCellStyle contentStyle, ProgressCallback callback) {
        int total = packages.size();
        int updateInterval = Math.max(1, total / 20); // 每5%更新一次进度
        
        for (int i = 0; i < packages.size(); i++) {
            PackageInfo pkg = packages.get(i);
            XSSFRow row = sheet.createRow(i + 1);
            
            createCell(row, 0, getAppNameInEnglish(pkg), contentStyle);
            createCell(row, 1, pkg.versionName != null ? pkg.versionName : "N/A", contentStyle);
            createCell(row, 2, pkg.packageName, contentStyle);
            createCell(row, 3, pkg.applicationInfo.sourceDir, contentStyle);
            
            adjustRowHeight(row);
            
            // 更新进度（50% - 85%之间）
            if (callback != null && (i % updateInterval == 0 || i == total - 1)) {
                int progress = 50 + (int)(35.0 * (i + 1) / total);
                callback.onProgress(progress, "正在处理应用 " + (i + 1) + "/" + total);
            }
        }
    }
    
    /**
     * 获取英文应用名称（兼容Android 14+，优先返回非本地化标签）
     */
    private String getAppNameInEnglish(PackageInfo pkg) {
        ApplicationInfo ai = pkg.applicationInfo;
        
        // 1. 优先尝试获取非本地化标签（Android官方推荐）
        if (ai.nonLocalizedLabel != null) {
            return ai.nonLocalizedLabel.toString();
        }
        
        // 2. 从APK资源文件中强制解析英文名
        try {
            Resources res = packageManager.getResourcesForApplication(ai);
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
            Log.e(TAG, "解析应用名称失败: " + pkg.packageName, e);
        }
        
        // 3. 终极回退方案
        return ai.loadLabel(packageManager).toString();
    }
    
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
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        return style;
    }
    
    /**
     * 动态调整行高（基于列宽和字体尺寸计算实际行数）
     */
    private void adjustRowHeight(XSSFRow row) {
        float maxLines = 1f;
        
        for (Cell cell : row) {
            if (cell.getCellType() != CellType.STRING) continue;
            
            String text = cell.getStringCellValue();
            if (text == null || text.isEmpty()) continue;
            
            // 获取列宽（单位：字符数）
            float colWidthChars = row.getSheet().getColumnWidth(cell.getColumnIndex()) / 256f;
            
            // 计算每行可容纳字符数
            float charsPerLine = colWidthChars / CHAR_WIDTH_COEFFICIENT;
            
            // 精准计算行数（处理显式换行符）
            String[] explicitLines = text.split("\r\n");
            for (String line : explicitLines) {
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
        cell.setCellStyle(style);
    }
    
    /**
     * 通过MediaStore保存到Downloads
     */
    private boolean saveToDownloads(XSSFWorkbook workbook, String fileName) throws IOException {
        ContentValues values = new ContentValues();
        values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
        values.put(MediaStore.Downloads.MIME_TYPE, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        values.put(MediaStore.Downloads.IS_PENDING, 1);
        
        Uri uri = context.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
        if (uri == null) {
            throw new IOException("无法创建URI");
        }
        
        try (OutputStream os = context.getContentResolver().openOutputStream(uri)) {
            if (os == null) {
                throw new IOException("输出流为空");
            }
            workbook.write(os);
            values.clear();
            values.put(MediaStore.Downloads.IS_PENDING, 0);
            context.getContentResolver().update(uri, values, null, null);
            return true;
        }
    }
}
