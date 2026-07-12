package com.exampgd.application;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int REQUEST_OPEN = 1001;
    private static final int REQUEST_SAVE = 1002;
    private static final int MAX_HISTORY = 200;
    private static final int MAX_RUN_HISTORY = 50;
    private static final String PREFS_NAME = "html_previewer_prefs";
    private static final String PREF_DRAFT = "draft_html";
    private static final String PREF_RUN_HISTORY = "run_history_count";
    private static final String PREF_LANG = "app_lang";

    private EditText mEditor;
    private Button mBtnOpen;
    private Button mBtnSave;
    private Button mBtnRun;
    private Button mBtnClear;
    private Button mBtnUndo;
    private Button mBtnRedo;
    private Button mBtnFormat;
    private Button mBtnTheme;
    private Button mBtnFontDown;
    private Button mBtnFontUp;
    private Button mBtnHistory;
    private Button mBtnLang;
    private LinearLayout mRootLayout;

    private boolean mDarkMode = false;
    private ArrayList<String> mHistory = new ArrayList<>();
    private int mHistoryPos = -1;
    private boolean mIgnoreTextChange = false;
    private float mFontSize = 14f; // sp
    private SharedPreferences mPrefs;

    // 搜索替换相关
    private android.view.View mSearchPanel;
    private EditText mInputSearch;
    private EditText mInputReplace;
    private int mSearchIndex = -1;
    private Button mBtnSearch;

    // 运行历史
    private ArrayList<String> mRunHistory = new ArrayList<>();

    // 深色/浅色配色
    private static final int LIGHT_BG   = 0xFFE3F2FD;
    private static final int LIGHT_EDIT_BG = 0xFFFFFFFF;
    private static final int LIGHT_EDIT_TEXT = 0xFF212121;
    private static final int LIGHT_EDIT_HINT = 0xFF90CAF9;
    private static final int DARK_BG    = 0xFF263238;
    private static final int DARK_EDIT_BG = 0xFF37474F;
    private static final int DARK_EDIT_TEXT = 0xFFECEFF1;
    private static final int DARK_EDIT_HINT = 0xFF607D8B;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        mRootLayout = findViewById(R.id.root_layout);
        mEditor = findViewById(R.id.html_editor);
        mBtnOpen = findViewById(R.id.btn_open);
        mBtnSave = findViewById(R.id.btn_save);
        mBtnRun = findViewById(R.id.btn_run);
        mBtnClear = findViewById(R.id.btn_clear);
        mBtnUndo = findViewById(R.id.btn_undo);
        mBtnRedo = findViewById(R.id.btn_redo);
        mBtnFormat = findViewById(R.id.btn_format);
        mBtnTheme = findViewById(R.id.btn_theme);
        mBtnSearch = findViewById(R.id.btn_search);
        mBtnFontDown = findViewById(R.id.btn_font_down);
        mBtnFontUp = findViewById(R.id.btn_font_up);
        mBtnHistory = findViewById(R.id.btn_history);
        mBtnLang = findViewById(R.id.btn_lang);

        // SharedPreferences
        mPrefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        // 搜索替换面板组件
        mSearchPanel = findViewById(R.id.search_panel);
        mInputSearch = findViewById(R.id.input_search);
        mInputReplace = findViewById(R.id.input_replace);

        // 打开文件按钮
        mBtnOpen.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                String[] mimeTypes = {"text/html", "text/plain", "text/*", "application/xhtml+xml"};
                intent.setType("*/*");
                intent.putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes);
                startActivityForResult(intent, REQUEST_OPEN);
            }
        });

        // 保存文件按钮
        mBtnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("text/html");
                intent.putExtra(Intent.EXTRA_TITLE, "untitled.html");
                startActivityForResult(intent, REQUEST_SAVE);
            }
        });

        // 运行按钮 → 记录运行历史后跳转到全屏预览页面
        mBtnRun.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String html = mEditor.getText().toString().trim();
                if (!html.isEmpty()) {
                    saveRunHistory(html);
                    Intent intent = new Intent(MainActivity.this, PreviewActivity.class);
                    intent.putExtra("html_content", html);
                    startActivity(intent);
                }
            }
        });

        // 清空按钮
        mBtnClear.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mEditor.setText("");
            }
        });

        // 撤销按钮
        mBtnUndo.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                undo();
            }
        });

        // 重做按钮
        mBtnRedo.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                redo();
            }
        });

        // 格式化按钮
        mBtnFormat.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                formatHtml();
            }
        });

        // 深色/浅色切换
        mBtnTheme.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleTheme();
            }
        });

        // 搜索按钮 → 切换搜索面板显隐
        mBtnSearch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mSearchPanel.getVisibility() == View.GONE) {
                    mSearchPanel.setVisibility(View.VISIBLE);
                } else {
                    mSearchPanel.setVisibility(View.GONE);
                }
            }
        });

        // 字号缩小按钮
        mBtnFontDown.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mFontSize > 10f) {
                    mFontSize -= 2f;
                    mEditor.setTextSize(mFontSize);
                }
            }
        });

        // 字号放大按钮
        mBtnFontUp.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mFontSize < 30f) {
                    mFontSize += 2f;
                    mEditor.setTextSize(mFontSize);
                }
            }
        });

        // 运行历史按钮
        mBtnHistory.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showRunHistoryDialog();
            }
        });

        // 语言切换按钮
        mBtnLang.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                switchLanguage();
            }
        });

        // 搜索替换面板按钮
        findViewById(R.id.btn_prev).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { searchPrev(); }
        });
        findViewById(R.id.btn_next).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { searchNext(); }
        });
        findViewById(R.id.btn_replace_one).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { replaceOne(); }
        });
        findViewById(R.id.btn_replace_all).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { replaceAll(); }
        });

        // 监听文本变化 → 记录到历史栈
        mEditor.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                if (mIgnoreTextChange) return;
                pushHistory(s.toString());
            }
        });

        // 初始化标签快捷栏
        initTagBar();

        // 加载运行历史
        loadRunHistory();

        // 恢复草稿或加载默认示例 HTML
        String draft = mPrefs.getString(PREF_DRAFT, null);
        if (draft != null && !draft.trim().isEmpty()) {
            mEditor.setText(draft);
        } else {
            String demoHtml = "<!DOCTYPE html>\n<html>\n<head>\n" +
                    "<meta charset=\"UTF-8\">\n" +
                    "<title>" + getString(R.string.demo_html_title) + "</title>\n" +
                    "<style>\n" +
                    "body { font-family: sans-serif; background: #E3F2FD; padding: 20px; }\n" +
                    "h1 { color: #1976D2; }\n" +
                    "p { color: #333; font-size: 16px; }\n" +
                    "</style>\n</head>\n<body>\n" +
                    "<h1>" + getString(R.string.demo_html_h1) + "</h1>\n" +
                    "<p>" + getString(R.string.demo_html_p) + "</p>\n" +
                    "</body>\n</html>";
            mEditor.setText(demoHtml);
        }
    }

    // ========== 历史栈：撤销 / 重做 ==========
    private void pushHistory(String text) {
        // 如果和栈顶内容相同，不重复保存
        if (mHistoryPos >= 0 && mHistoryPos < mHistory.size() &&
                mHistory.get(mHistoryPos).equals(text)) {
            return;
        }
        // 删除当前位置之后的历史（新分支覆盖）
        while (mHistory.size() > mHistoryPos + 1) {
            mHistory.remove(mHistory.size() - 1);
        }
        mHistory.add(text);
        // 控制上限
        while (mHistory.size() > MAX_HISTORY) {
            mHistory.remove(0);
        }
        mHistoryPos = mHistory.size() - 1;
    }

    private void undo() {
        if (mHistoryPos <= 0) {
            Toast.makeText(this, getString(R.string.toast_no_undo), Toast.LENGTH_SHORT).show();
            return;
        }
        mHistoryPos--;
        restoreText(mHistory.get(mHistoryPos));
    }

    private void redo() {
        if (mHistoryPos >= mHistory.size() - 1) {
            Toast.makeText(this, getString(R.string.toast_no_redo), Toast.LENGTH_SHORT).show();
            return;
        }
        mHistoryPos++;
        restoreText(mHistory.get(mHistoryPos));
    }

    private void restoreText(String text) {
        mIgnoreTextChange = true;
        mEditor.setText(text);
        // 把光标移到末尾
        mEditor.setSelection(mEditor.length());
        mIgnoreTextChange = false;
    }

    // ========== 深色模式切换 ==========
    private void toggleTheme() {
        mDarkMode = !mDarkMode;
        if (mDarkMode) {
            mRootLayout.setBackgroundColor(DARK_BG);
            mEditor.setBackgroundColor(DARK_EDIT_BG);
            mEditor.setTextColor(DARK_EDIT_TEXT);
            mEditor.setHintTextColor(DARK_EDIT_HINT);
            mBtnTheme.setText(getString(R.string.btn_theme_light));
        } else {
            mRootLayout.setBackgroundColor(LIGHT_BG);
            mEditor.setBackgroundColor(LIGHT_EDIT_BG);
            mEditor.setTextColor(LIGHT_EDIT_TEXT);
            mEditor.setHintTextColor(LIGHT_EDIT_HINT);
            mBtnTheme.setText(getString(R.string.btn_theme_dark));
        }
    }

    // ========== HTML 格式化 ==========
    private void formatHtml() {
        String html = mEditor.getText().toString();
        if (html.trim().isEmpty()) return;

        String formatted = simpleIndentHtml(html);
        mIgnoreTextChange = true;
        mEditor.setText(formatted);
        mIgnoreTextChange = false;
        pushHistory(formatted);
        Toast.makeText(this, getString(R.string.toast_formatted), Toast.LENGTH_SHORT).show();
    }

    private String simpleIndentHtml(String html) {
        StringBuilder result = new StringBuilder();
        int indent = 0;
        boolean inTag = false;
        boolean inString = false;
        char quoteChar = 0;

        String[] selfClosing = {"br", "hr", "img", "input", "meta", "link", "area", "base", "col", "embed", "source", "track", "wbr"};
        java.util.Set<String> selfCloseSet = new java.util.HashSet<>();
        for (String s : selfClosing) selfCloseSet.add(s);

        for (int i = 0; i < html.length(); i++) {
            char c = html.charAt(i);

            if (inString) {
                result.append(c);
                if (c == quoteChar && (i == 0 || html.charAt(i - 1) != '\\')) {
                    inString = false;
                }
                continue;
            }

            if (c == '<') {
                inTag = true;
            } else if (c == '>') {
                inTag = false;
                result.append(c);

                String tagContent = extractLastTag(result.toString());
                if (tagContent != null) {
                    String tagName = tagContent.replace("/", "").split("\\s")[0].toLowerCase();
                    if (!tagName.isEmpty()) {
                        if (tagContent.startsWith("/")) {
                            indent = Math.max(0, indent - 1);
                            result.setLength(result.length() - tagContent.length() - 2);
                            result.append('\n');
                            appendIndent(result, indent);
                            result.append('<').append(tagContent).append('>');
                        } else if (!selfCloseSet.contains(tagName) && !tagContent.endsWith("/")) {
                            result.append('\n');
                            indent++;
                            appendIndent(result, indent);
                        } else {
                            result.append('\n');
                            appendIndent(result, indent);
                        }
                    }
                }
                continue;
            } else if (c == '"' || c == '\'') {
                inString = true;
                quoteChar = c;
            }

            result.append(c);
        }

        return result.toString().replaceAll("\n{3,}", "\n\n").trim();
    }

    private String extractLastTag(String text) {
        int lastOpen = text.lastIndexOf('<');
        int lastClose = text.lastIndexOf('>');
        if (lastOpen >= 0 && lastClose > lastOpen) {
            String tag = text.substring(lastOpen + 1, lastClose).trim();
            if (tag.contains("\n")) return null;
            return tag;
        }
        return null;
    }

    private void appendIndent(StringBuilder sb, int count) {
        for (int i = 0; i < count; i++) {
            sb.append("    ");
        }
    }

    // ========== 文件操作回调 ==========
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;

        if (requestCode == REQUEST_OPEN) {
            try {
                InputStream input = getContentResolver().openInputStream(uri);
                BufferedReader reader = new BufferedReader(new InputStreamReader(input, "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    if (sb.length() > 0) sb.append("\n");
                    sb.append(line);
                }
                reader.close();
                input.close();
                mEditor.setText(sb.toString());
                Toast.makeText(this, getString(R.string.toast_opened), Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, getString(R.string.toast_read_failed) + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        } else if (requestCode == REQUEST_SAVE) {
            try {
                OutputStream output = getContentResolver().openOutputStream(uri);
                OutputStreamWriter writer = new OutputStreamWriter(output, "UTF-8");
                writer.write(mEditor.getText().toString());
                writer.close();
                output.close();
                Toast.makeText(this, getString(R.string.toast_saved), Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, getString(R.string.toast_save_failed) + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }
    }

    // ========== 标签快捷栏 ==========
    private void initTagBar() {
        LinearLayout container = findViewById(R.id.tag_bar);

        String[][] tags = {
            {"<div>",   "<div>\u200B\n    \n</div>"},
            {"<p>",     "<p>\u200B</p>"},
            {"<a>",     "<a href=\"\u200B\">" + getString(R.string.tag_link) + "</a>"},
            {"<img>",   "<img src=\"\u200B\" alt=\"" + getString(R.string.tag_image) + "\">"},
            {"<table>", "<table>\u200B\n    <tr>\n        <td></td>\n    </tr>\n</table>"},
            {"<ul>",    "<ul>\u200B\n    <li></li>\n</ul>"},
            {"<h1>",    "<h1>\u200B</h1>"},
            {"<style>", "<style>\u200B\n    \n</style>"},
            {"<br>",    "<br>\u200B"},
            {"<!-- -->", "<!-- \u200B -->"},
        };

        for (final String[] tag : tags) {
            Button btn = new Button(this);
            btn.setText(tag[0]);
            btn.setTextColor(0xFFFFFFFF);
            btn.setTextSize(12);
            btn.setPadding(12, 4, 12, 4);
            btn.setMinWidth(0);
            btn.setMinimumWidth(0);
            btn.setBackgroundColor(0xFF1565C0);
            btn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    insertTag(tag[1]);
                }
            });

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            params.setMargins(2, 0, 2, 0);
            container.addView(btn, params);
        }
    }

    private void insertTag(String template) {
        int start = mEditor.getSelectionStart();
        int end = mEditor.getSelectionEnd();

        int cursorOffset = template.indexOf('\u200B');
        String text;
        if (cursorOffset >= 0) {
            text = template.substring(0, cursorOffset) + template.substring(cursorOffset + 1);
        } else {
            text = template;
        }

        String before = mEditor.getText().toString().substring(0, start);
        String selected = mEditor.getText().toString().substring(start, end);
        String after = mEditor.getText().toString().substring(end);

        if (end > start && cursorOffset >= 0) {
            String beforeCursor = template.substring(0, cursorOffset);
            String afterCursor = template.substring(cursorOffset + 1);
            mEditor.setText(before + beforeCursor + selected + afterCursor + after);
            mEditor.setSelection(start + beforeCursor.length() + selected.length() + afterCursor.length());
        } else {
            mEditor.setText(before + text + after);
            if (cursorOffset >= 0) {
                mEditor.setSelection(start + cursorOffset);
            } else {
                mEditor.setSelection(start + text.length());
            }
        }
    }

    // ========== 搜索替换 ==========
    private void searchNext() {
        String keyword = mInputSearch.getText().toString();
        if (keyword.isEmpty()) return;
        String content = mEditor.getText().toString();
        int from = mEditor.getSelectionEnd();
        if (mSearchIndex >= 0 && from == mEditor.getSelectionStart()) {
            from = Math.min(from + 1, content.length());
        }
        int idx = content.indexOf(keyword, from);
        if (idx < 0 && from > 0) {
            idx = content.indexOf(keyword, 0);
        }
        if (idx >= 0) {
            mEditor.setSelection(idx, idx + keyword.length());
            mSearchIndex = idx;
        } else {
            Toast.makeText(this, getString(R.string.toast_not_found), Toast.LENGTH_SHORT).show();
        }
    }

    private void searchPrev() {
        String keyword = mInputSearch.getText().toString();
        if (keyword.isEmpty()) return;
        String content = mEditor.getText().toString();
        int from = mEditor.getSelectionStart();
        if (mSearchIndex >= 0 && from == mEditor.getSelectionEnd()) {
            from = Math.max(from - 1, 0);
        }
        int idx = content.lastIndexOf(keyword, Math.max(0, from - 1));
        if (idx < 0) {
            idx = content.lastIndexOf(keyword);
        }
        if (idx >= 0) {
            mEditor.setSelection(idx, idx + keyword.length());
            mSearchIndex = idx;
        } else {
            Toast.makeText(this, getString(R.string.toast_not_found), Toast.LENGTH_SHORT).show();
        }
    }

    private void replaceOne() {
        String keyword = mInputSearch.getText().toString();
        String replacement = mInputReplace.getText().toString();
        if (keyword.isEmpty()) return;
        int selStart = mEditor.getSelectionStart();
        int selEnd = mEditor.getSelectionEnd();
        if (selStart < selEnd && mEditor.getText().toString().substring(selStart, selEnd).equals(keyword)) {
            mIgnoreTextChange = true;
            mEditor.getText().replace(selStart, selEnd, replacement);
            mIgnoreTextChange = false;
            mEditor.setSelection(selStart + replacement.length());
            pushHistory(mEditor.getText().toString());
        }
        searchNext();
    }

    private void replaceAll() {
        String keyword = mInputSearch.getText().toString();
        String replacement = mInputReplace.getText().toString();
        if (keyword.isEmpty()) return;
        String content = mEditor.getText().toString();
        String newText = content.replace(keyword, replacement);
        if (!newText.equals(content)) {
            mIgnoreTextChange = true;
            mEditor.setText(newText);
            mIgnoreTextChange = false;
            pushHistory(newText);
            Toast.makeText(this, getString(R.string.toast_replaced_all), Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, getString(R.string.toast_no_match), Toast.LENGTH_SHORT).show();
        }
    }

    // ========== 运行历史 ==========
    private void saveRunHistory(String html) {
        // 取前80字符作为标题
        String title = html.replace("\n", " ").replace("\r", " ").trim();
        if (title.length() > 80) title = title.substring(0, 77) + "...";
        long time = System.currentTimeMillis();
        String entry = time + "|" + title + "|" + html;

        // 去重：如果和最新一条内容相同则跳过
        if (!mRunHistory.isEmpty()) {
            String lastEntry = mRunHistory.get(0);
            int pipe2 = lastEntry.indexOf('|', lastEntry.indexOf('|') + 1);
            if (pipe2 >= 0) {
                String lastHtml = lastEntry.substring(pipe2 + 1);
                if (lastHtml.equals(html)) return;
            }
        }

        mRunHistory.add(0, entry);
        while (mRunHistory.size() > MAX_RUN_HISTORY) {
            mRunHistory.remove(mRunHistory.size() - 1);
        }
        persistRunHistory();
    }

    private void persistRunHistory() {
        SharedPreferences.Editor editor = mPrefs.edit();
        editor.putInt(PREF_RUN_HISTORY, mRunHistory.size());
        for (int i = 0; i < mRunHistory.size(); i++) {
            editor.putString("run_" + i, mRunHistory.get(i));
        }
        editor.apply();
    }

    private void loadRunHistory() {
        int count = mPrefs.getInt(PREF_RUN_HISTORY, 0);
        mRunHistory.clear();
        for (int i = 0; i < count; i++) {
            String entry = mPrefs.getString("run_" + i, null);
            if (entry != null) {
                mRunHistory.add(entry);
            }
        }
    }

    private void showRunHistoryDialog() {
        if (mRunHistory.isEmpty()) {
            Toast.makeText(this, getString(R.string.toast_no_run_history), Toast.LENGTH_SHORT).show();
            return;
        }

        // 构建显示列表（时间 + 标题）
        final String[] items = new String[mRunHistory.size()];
        for (int i = 0; i < mRunHistory.size(); i++) {
            String entry = mRunHistory.get(i);
            int pipe1 = entry.indexOf('|');
            int pipe2 = entry.indexOf('|', pipe1 + 1);
            if (pipe2 < 0) pipe2 = entry.length();
            long time = Long.parseLong(entry.substring(0, pipe1));
            String title = entry.substring(pipe1 + 1, pipe2);
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault());
            String timeStr = sdf.format(new java.util.Date(time));
            items[i] = timeStr + "  " + title;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(getString(R.string.dialog_history_title));
        builder.setItems(items, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                String entry = mRunHistory.get(which);
                int pipe1 = entry.indexOf('|');
                int pipe2 = entry.indexOf('|', pipe1 + 1);
                if (pipe2 >= 0) {
                    String html = entry.substring(pipe2 + 1);
                    mIgnoreTextChange = true;
                    mEditor.setText(html);
                    mIgnoreTextChange = false;
                    pushHistory(html);
                    Toast.makeText(MainActivity.this, getString(R.string.toast_restored), Toast.LENGTH_SHORT).show();
                }
            }
        });
        builder.setNegativeButton(getString(R.string.dialog_close), null);
        builder.setPositiveButton(getString(R.string.dialog_clear_history), new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                mRunHistory.clear();
                SharedPreferences.Editor editor = mPrefs.edit();
                editor.putInt(PREF_RUN_HISTORY, 0);
                editor.remove(PREF_DRAFT);
                editor.apply();
                Toast.makeText(MainActivity.this, getString(R.string.toast_history_cleared), Toast.LENGTH_SHORT).show();
            }
        });
        builder.show();
    }

    // ========== 语言切换 ==========
    private void switchLanguage() {
        String currentLang = mPrefs.getString(PREF_LANG, "zh");
        String newLang = currentLang.equals("zh") ? "en" : "zh";
        mPrefs.edit().putString(PREF_LANG, newLang).apply();
        applyLanguage(newLang);
        // 重建 Activity 使语言生效
        recreate();
    }

    private void applyLanguage(String lang) {
        Locale locale = new Locale(lang);
        Locale.setDefault(locale);
        Configuration config = new Configuration();
        config.locale = locale;
        getResources().updateConfiguration(config, getResources().getDisplayMetrics());
    }

    // ========== 自动保存草稿 ==========
    @Override
    protected void onPause() {
        super.onPause();
        String current = mEditor.getText().toString();
        mPrefs.edit().putString(PREF_DRAFT, current).apply();
    }
}