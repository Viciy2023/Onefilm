package com.onefilm.android.tv.ui.activity;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.MenuItem;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.Toolbar;
import androidx.viewbinding.ViewBinding;

import com.onefilm.android.tv.R;
import com.onefilm.android.tv.databinding.ActivityFileBinding;
import com.onefilm.android.tv.databinding.DialogSubtitleApiBinding;
import com.onefilm.android.tv.ui.adapter.FileAdapter;
import com.onefilm.android.tv.ui.base.BaseActivity;
import com.onefilm.android.tv.utils.PermissionUtil;
import com.github.catvod.utils.Path;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class FileActivity extends BaseActivity implements FileAdapter.OnClickListener {

    private ActivityFileBinding mBinding;
    private FileAdapter mAdapter;
    private File dir;
    private File navRoot;
    private boolean pickingRoot = true;

    @Override
    protected ViewBinding getBinding() {
        return mBinding = ActivityFileBinding.inflate(getLayoutInflater());
    }

    @Override
    public void setSupportActionBar(@Nullable Toolbar toolbar) {
        super.setSupportActionBar(toolbar);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        setTitle("");
    }

    @Override
    protected void initView(Bundle savedInstanceState) {
        setSupportActionBar(mBinding.toolbar);
        setRecyclerView();
        checkPermission();
    }

    private void applyTheme() {
        boolean dark = isDarkTheme();
        int bg = canvasColor(dark);
        mBinding.getRoot().setBackgroundColor(bg);
        mBinding.toolbar.setBackgroundColor(bg);
        mBinding.toolbar.setNavigationIconTint(labelColor(dark));
        mBinding.title.setTextColor(labelColor(dark));
        mBinding.title.setText(pickingRoot ? "选择目录路径" : (dir != null ? dir.getAbsolutePath() : ""));
        mAdapter.setThemeColors(cardColor(dark), labelColor(dark), label2Color(dark), borderColor(dark), iconColor(dark));
    }

    private void setRecyclerView() {
        mBinding.recycler.setHasFixedSize(true);
        mBinding.recycler.setAdapter(mAdapter = new FileAdapter(this));
    }

    private void checkPermission() {
        PermissionUtil.requestFile(this, allGranted -> showRootPicker());
    }

    private void update(File dir) {
        this.dir = dir;
        applyTheme();
        mBinding.recycler.scrollToPosition(0);
        mAdapter.addAll(Path.list(dir));
        mBinding.progressLayout.showContent(true, mAdapter.getItemCount());
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == android.R.id.home) onBackInvoked();
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onBackInvoked() {
        if (pickingRoot || dir == null) {
            super.onBackInvoked();
        } else if (navRoot != null && (dir.equals(navRoot) || dir.getParentFile() == null)) {
            showRootPicker();
        } else {
            update(dir.getParentFile());
        }
    }
    // 与 TvosLightPalette / TvosDarkPalette 色值一一对应的主题色（不改 token 本身）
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
    private List<FileAdapter.Item> buildRootEntries() {
        List<FileAdapter.Item> out = new ArrayList<>();
        File internal = Path.root();
        out.add(new FileAdapter.Item(internal, "内部存储", internal.getAbsolutePath(), null, true));
        File storageDir = new File("/storage");
        File[] mounts = storageDir.listFiles();
        if (mounts != null) {
            java.util.Arrays.sort(mounts);
            for (File f : mounts) {
                String n = f.getName();
                if ("emulated".equals(n) || "self".equals(n)) continue;
                if (f.isDirectory() && f.canRead()) {
                    out.add(new FileAdapter.Item(f, "外置存储 / U盘", f.getAbsolutePath(), null, true));
                }
            }
        }
        out.add(new FileAdapter.Item(null, "自定义路径…", "手动输入完整目录路径打开", "custom_path", true));
        return out;
    }

    private void showRootPicker() {
        pickingRoot = true;
        dir = null;
        navRoot = null;
        applyTheme();
        mAdapter.addItems(buildRootEntries());
        mBinding.progressLayout.showContent(true, mAdapter.getItemCount());
    }

    private void openDirectory(File target) {
        if (target == null || !target.isDirectory() || !target.canRead()) {
            android.widget.Toast.makeText(this, "目录不存在或无读取权限，请检查路径", android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        openDirectory(target, target);
    }

    private void openDirectory(File target, File rootDir) {
        pickingRoot = false;
        navRoot = rootDir != null ? rootDir : target;
        update(target);
    }

    private void showCustomPathDialog() {
        final DialogSubtitleApiBinding dialogBinding = DialogSubtitleApiBinding.inflate(getLayoutInflater());
        boolean dark = isDarkTheme();
        androidx.appcompat.view.ContextThemeWrapper ctx = new androidx.appcompat.view.ContextThemeWrapper(
                this, dark ? com.google.android.material.R.style.Theme_Material3_Dark : com.google.android.material.R.style.Theme_Material3_Light);
        dialogBinding.text.setHint("输入完整目录路径，如 /storage/emulated/0/Movies");
        dialogBinding.text.setText(Path.root().getAbsolutePath());
        dialogBinding.text.setSelection(dialogBinding.text.getText().length());
        new MaterialAlertDialogBuilder(ctx)
                .setTitle("自定义目录路径")
                .setView(dialogBinding.getRoot())
                .setPositiveButton(R.string.dialog_positive, (d, w) -> {
                    String raw = dialogBinding.text.getText() == null ? "" : dialogBinding.text.getText().toString().trim();
                    openCustomPath(raw);
                })
                .setNegativeButton(R.string.dialog_negative, null)
                .show();
    }

    private void openCustomPath(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            android.widget.Toast.makeText(this, "请输入目录路径", android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        String path = raw.trim().replaceFirst("^file:/+", "/");
        File f = new File(path);
        if (!f.isAbsolute()) f = new File(Path.root(), path);
        if (!f.isDirectory() || !f.canRead()) {
            android.widget.Toast.makeText(this, "目录不存在或无法读取：" + path, android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        openDirectory(f, f);
    }

    @Override
    public void onSpecialItemClick(String actionId) {
        if ("custom_path".equals(actionId)) showCustomPathDialog();
    }

    @Override
    public void onItemClick(File file) {
        if (file == null) return;
        if (pickingRoot) {
            openDirectory(file, file);
            return;
        }
        if (file.isDirectory()) {
            update(file);
        } else {
            setResult(RESULT_OK, new Intent().setData(Uri.fromFile(file)));
            finish();
        }
    }
}
