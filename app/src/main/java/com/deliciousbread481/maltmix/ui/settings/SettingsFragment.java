package com.deliciousbread481.maltmix.ui.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.deliciousbread481.maltmix.databinding.FragmentSettingsBinding;
import com.deliciousbread481.maltmix.util.LogDialog;
import com.deliciousbread481.maltmix.util.SettingsStore;
import com.deliciousbread481.maltmix.util.VolumeStore;

import java.io.File;
import java.util.Map;

public class SettingsFragment extends Fragment {

    private FragmentSettingsBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        int theme = SettingsStore.getThemeMode(requireContext());
        if (theme == SettingsStore.THEME_LIGHT) {
            binding.radioLight.setChecked(true);
        } else if (theme == SettingsStore.THEME_DARK) {
            binding.radioDark.setChecked(true);
        } else {
            binding.radioSystem.setChecked(true);
        }
        binding.radioGroupTheme.setOnCheckedChangeListener((g, id) -> {
            int mode = SettingsStore.THEME_SYSTEM;
            if (id == binding.radioLight.getId()) {
                mode = SettingsStore.THEME_LIGHT;
            } else if (id == binding.radioDark.getId()) {
                mode = SettingsStore.THEME_DARK;
            }
            SettingsStore.setThemeMode(requireContext(), mode);
            SettingsStore.applyTheme(requireContext());
        });

        binding.btnClearVolumes.setOnClickListener(v ->
                new AlertDialog.Builder(requireContext())
                        .setTitle("重置音量配置")
                        .setMessage("确定清除所有歌曲的独立音量配置？")
                        .setPositiveButton("清除", (d, w) -> {
                            VolumeStore.clear(requireContext());
                            refreshVolumeList();
                        })
                        .setNegativeButton("取消", null)
                        .show());

        binding.btnClearCache.setOnClickListener(v -> clearCache());

        refreshVolumeList();
        refreshCacheSize();
    }

    private void refreshVolumeList() {
        binding.volumeList.removeAllViews();
        Map<String, Integer> map = VolumeStore.loadAll(requireContext());
        if (map.isEmpty()) {
            TextView empty = new TextView(requireContext());
            empty.setText("暂无独立音量配置");
            empty.setTextColor(0xFF888888);
            binding.volumeList.addView(empty);
            return;
        }
        for (Map.Entry<String, Integer> e : map.entrySet()) {
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            TextView name = new TextView(requireContext());
            name.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            name.setText(e.getKey() + "  →  " + e.getValue() + "%");
            TextView del = new TextView(requireContext());
            del.setText("删除");
            del.setTextColor(0xFFC62828);
            del.setPadding(24, 8, 0, 8);
            del.setOnClickListener(v -> {
                VolumeStore.removeVolume(requireContext(), e.getKey());
                refreshVolumeList();
            });
            row.addView(name);
            row.addView(del);
            binding.volumeList.addView(row);
        }
    }

    private void refreshCacheSize() {
        binding.textCacheSize.setText("计算中…");
        new Thread(() -> {
            long size = dirSize(requireContext().getCacheDir())
                    + dirSize(requireContext().getExternalCacheDir());
            String text = "缓存占用：" + formatSize(size);
            if (isAdded()) {
                requireActivity().runOnUiThread(() ->
                        binding.textCacheSize.setText(text));
            }
        }).start();
    }

    private void clearCache() {
        binding.btnClearCache.setEnabled(false);
        new Thread(() -> {
            try {
                Glide.get(requireContext()).clearDiskCache();
            } catch (Exception ignored) {}
            deleteContents(requireContext().getCacheDir());
            deleteContents(requireContext().getExternalCacheDir());
            if (isAdded()) {
                requireActivity().runOnUiThread(() -> {
                    binding.btnClearCache.setEnabled(true);
                    refreshCacheSize();
                    LogDialog.toast(requireContext(), "缓存已清除");
                });
            }
        }).start();
    }

    private static long dirSize(File dir) {
        if (dir == null || !dir.exists()) return 0;
        long size = 0;
        File[] files = dir.listFiles();
        if (files == null) return 0;
        for (File f : files) {
            size += f.isDirectory() ? dirSize(f) : f.length();
        }
        return size;
    }

    private static void deleteContents(File dir) {
        if (dir == null || !dir.exists()) return;
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.isDirectory()) {
                deleteContents(f);
            }
            f.delete();
        }
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        if (bytes < 1024L * 1024 * 1024)
            return String.format("%.1f MB", bytes / 1024.0 / 1024);
        return String.format("%.1f GB", bytes / 1024.0 / 1024 / 1024);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}