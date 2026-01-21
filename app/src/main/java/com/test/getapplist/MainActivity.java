package com.test.getapplist;

import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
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

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private static final String SELF_PACKAGE_NAME = "com.test.getapplist";
    private static final String TAG = "MainActivity";
    
    private ProgressBar progressBar;
    private TextView statusText;
    private ExecutorService executor;
    private ExcelExporter excelExporter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // 防止 POI 报错（StAX 工厂）
        System.setProperty("org.apache.poi.javax.xml.stream.XMLInputFactory", "com.fasterxml.aalto.stax.InputFactoryImpl");
        System.setProperty("org.apache.poi.javax.xml.stream.XMLOutputFactory", "com.fasterxml.aalto.stax.OutputFactoryImpl");
        System.setProperty("org.apache.poi.javax.xml.stream.XMLEventFactory", "com.fasterxml.aalto.stax.EventFactoryFactoryImpl");

        executor = Executors.newSingleThreadExecutor();
        excelExporter = new ExcelExporter(this);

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
        String deviceModel = Build.MODEL;
        int lastSpaceIndex = deviceModel.lastIndexOf(' ');
        if (lastSpaceIndex >= 0 && lastSpaceIndex < deviceModel.length() - 1) {
            input.setText(deviceModel.substring(lastSpaceIndex + 1));
        } else {
            input.setText(deviceModel);
        }
        input.setSelection(input.getText().length());

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_title)
                .setView(dialogView)
                .setPositiveButton(R.string.dialog_positive, null)
                .setNegativeButton(R.string.dialog_negative, null)
                .show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String projectName = input.getText().toString().trim();
            if (projectName.isEmpty()) {
                Toast.makeText(this, R.string.project_name_empty, Toast.LENGTH_SHORT).show();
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
        statusText.setText(R.string.status_preparing);

        executor.execute(() -> {
            try {
                // 获取已安装应用列表
                List<PackageInfo> packages = getInstalledPackages();
                List<PackageInfo> filteredPackages = new ArrayList<>();
                for (PackageInfo pkg : packages) {
                    if (!SELF_PACKAGE_NAME.equals(pkg.packageName)) {
                        filteredPackages.add(pkg);
                    }
                }

                int total = filteredPackages.size();
                
                // 更新进度：准备阶段
                runOnUiThread(() -> {
                    progressBar.setProgress(10);
                    statusText.setText(getString(R.string.status_preparing) + " (" + total + " 个应用)");
                });
                
                // 生成Excel文件（带进度回调）
                String fileNameSuffix = getString(R.string.fileName);
                boolean success = excelExporter.exportToExcel(filteredPackages, projectName, fileNameSuffix, 
                    (progress, message) -> {
                        // 在UI线程更新进度
                        runOnUiThread(() -> {
                            progressBar.setProgress(progress);
                            if (message != null && !message.isEmpty()) {
                                statusText.setText(message);
                            }
                        });
                    });
                
                // 更新进度：完成
                runOnUiThread(() -> {
                    progressBar.setProgress(100);
                    if (success) {
                        statusText.setText(R.string.status_export_success);
                    } else {
                        statusText.setText(R.string.status_export_failed_unknown);
                    }
                    progressBar.setVisibility(View.GONE);
                });

            } catch (Exception e) {
                Log.e(TAG, "导出失败", e);
                final String msg = e.getMessage();
                runOnUiThread(() -> {
                    statusText.setText(getString(R.string.export_failed, msg != null ? msg : "异常"));
                    progressBar.setProgress(100);
                    new android.os.Handler(getMainLooper()).postDelayed(
                            () -> progressBar.setVisibility(View.GONE), 3000);
                });
            }
        });
    }
    /**
     * 获取已安装应用列表
     */
    private List<PackageInfo> getInstalledPackages() {
        return getPackageManager().getInstalledPackages(PackageManager.PackageInfoFlags.of(0));
    }
}