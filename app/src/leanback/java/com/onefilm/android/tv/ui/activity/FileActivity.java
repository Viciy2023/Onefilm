package com.onefilm.android.tv.ui.activity;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

import androidx.viewbinding.ViewBinding;

import com.onefilm.android.tv.databinding.ActivityFileBinding;
import com.onefilm.android.tv.ui.adapter.FileAdapter;
import com.onefilm.android.tv.ui.base.BaseActivity;
import com.onefilm.android.tv.utils.PermissionUtil;
import com.onefilm.android.tv.utils.ResUtil;
import com.github.catvod.utils.Path;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class FileActivity extends BaseActivity implements FileAdapter.OnClickListener {

    private ActivityFileBinding mBinding;
    private FileAdapter mAdapter;
    private File dir;
    private File browseRoot;

    @Override
    protected ViewBinding getBinding() {
        return mBinding = ActivityFileBinding.inflate(getLayoutInflater());
    }

    @Override
    protected void initView(Bundle savedInstanceState) {
        setRecyclerView();
        checkPermission();
    }

    private void applyTheme() {
        boolean dark = isDarkTheme();
        mBinding.getRoot().setBackgroundColor(canvasColor(dark));
        mBinding.title.setTextColor(labelColor(dark));
        mBinding.title.setText(dir != null ? dir.getAbsolutePath() : "选择目录");
        mAdapter.setThemeColors(cardColor(dark), labelColor(dark), label2Color(dark),
                focusColor(dark), focusFgColor(dark), borderColor(dark), iconColor(dark));
    }

    private void setRecyclerView() {
        mBinding.recycler.setHasFixedSize(true);
        mBinding.recycler.setVerticalSpacing(ResUtil.dp2px(16));
        mBinding.recycler.setAdapter(mAdapter = new FileAdapter(this));
        applyTheme();
    }

    private void checkPermission() {
        PermissionUtil.requestFile(this, allGranted -> showFolderPicker());
    }

    @Override
    protected void onBackInvoked() {
        if (dir != null && browseRoot != null && !dir.equals(browseRoot) && dir.getParentFile() != null) {
            update(dir.getParentFile());
        } else {
            super.onBackInvoked();
        }
    }
    // 与 TvosLightPalette / TvosDarkPalette 色值一致的主题色（适配 App 当前明暗主题）
    private boolean isDarkTheme() {
        int mode = com.github.catvod.utils.Prefers.getInt("compose_theme_mode", 0);
        if (mode == 1) return true;
        if (mode == 0) return false;
        return (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    private int canvasColor(boolean dark) { return dark ? 0xFF0E0E10 : 0xFFF2F2F7; }
    private int cardColor(boolean dark) { return dark ? 0xFF1C1C1E : 0xFFFFFFFF; }
    private int labelColor(boolean dark) { return dark ? 0xFFF5F5F7 : 0xFF1C1C1E; }
    private int label2Color(boolean dark) { return dark ? 0xFF9A9AA0 : 0xFF636366; }
    private int focusColor(boolean dark) { return dark ? 0xFFFFFFFF : 0xFF1C1C1E; }
    private int focusFgColor(boolean dark) { return dark ? 0xFF000000 : 0xFFFFFFFF; }
    private int borderColor(boolean dark) { return dark ? 0x1AFFFFFF : 0x1A3C3C43; }
    private int iconColor(boolean dark) { return dark ? 0xFFD1D1D6 : 0xFF3A3A3C; }
    private void showFolderPicker() {
        applyTheme();
        mBinding.progressLayout.showContent(true, mAdapter.getItemCount());
        TvFolderPickerHost.show(this, pickerInitialPath(), new TvFolderPickerHost.Callback() {
            @Override
            public void onDismiss() {
                if (dir == null) {
                    finish();
                    return;
                }
                applyTheme();
            }

            @Override
            public void onPick(String path) {
                if (path == null || path.trim().isEmpty()) {
                    applyTheme();
                    return;
                }
                File target = new File(path.trim());
                if (!target.isDirectory() || !target.canRead()) {
                    android.widget.Toast.makeText(FileActivity.this, "目录不存在或无读取权限，请重新选择", android.widget.Toast.LENGTH_SHORT).show();
                    showFolderPicker();
                    return;
                }
                browseRoot = target;
                dir = target;
                refreshList();
            }
        });
    }

    private String pickerInitialPath() {
        return dir != null ? dir.getAbsolutePath() : Path.root().getAbsolutePath();
    }

    private void refreshList() {
        applyTheme();
        mBinding.title.setText(dir.getAbsolutePath());
        List<FileAdapter.Item> rows = new ArrayList<>();
        rows.add(new FileAdapter.Item(null, "选择其他目录…", dir.getAbsolutePath(), "change_dir", true));
        for (File f : Path.list(dir)) {
            rows.add(new FileAdapter.Item(f, f.getName(), null, null, f.isDirectory()));
        }
        mAdapter.addItems(rows);
        mBinding.progressLayout.showContent(true, mAdapter.getItemCount());
    }

    @Override
    public void onSpecialItemClick(String actionId) {
        if ("change_dir".equals(actionId)) showFolderPicker();
    }

    @Override
    public void onItemClick(File file) {
        if (file == null) return;
        if (file.isDirectory()) {
            update(file);
        } else {
            setResult(RESULT_OK, new Intent().setData(Uri.fromFile(file)));
            finish();
        }
    }

    private void update(File target) {
        if (target == null || !target.isDirectory()) return;
        dir = target;
        refreshList();
    }

    @Override
    protected void onDestroy() {
        TvFolderPickerHost.dismiss(this);
        super.onDestroy();
    }
}
