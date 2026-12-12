package org.od9.dsp;

import android.app.Activity;
import android.app.Dialog;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Full-screen list to choose from, with a search field and group buttons once the list is long. */
final class Picker {
    static final int SEARCH_FROM = 10;

    static final class Item {
        final String title, detail, group;
        final Object tag;

        /** A null group keeps the item in the list whatever the filter. */
        Item(String title, String detail, String group, Object tag) {
            this.title = title;
            this.detail = detail;
            this.group = group;
            this.tag = tag;
        }
    }

    interface Pick {
        void picked(Item item);
    }

    private Picker() {
    }

    static void show(Activity a, String title, List<Item> items, Pick pick) {
        Dialog d = new Dialog(a, android.R.style.Theme_Material_NoActionBar_Fullscreen);
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        LinearLayout root = Ui.column(a);
        root.setBackgroundColor(Ui.BG);
        root.setPadding(4, 4, 4, 4);

        List<Item> shown = new ArrayList<>(items);
        String[] group = {null};
        String[] query = {""};
        BaseAdapter adapter = new BaseAdapter() {
            @Override
            public int getCount() {
                return shown.size();
            }

            @Override
            public Object getItem(int i) {
                return shown.get(i);
            }

            @Override
            public long getItemId(int i) {
                return i;
            }

            @Override
            public View getView(int i, View old, ViewGroup parent) {
                LinearLayout row = Ui.column(a);
                row.setMinimumHeight(Ui.TOUCH);
                row.setPadding(16, 6, 16, 6);
                row.setGravity(android.view.Gravity.CENTER_VERTICAL);
                Item it = shown.get(i);
                row.addView(Ui.label(a, it.title, 20, Ui.TEXT));
                if (it.detail != null) {
                    row.addView(Ui.label(a, it.detail, 18, Ui.DIM));
                }
                return row;
            }
        };
        Runnable filter = () -> {
            shown.clear();
            String q = query[0].toLowerCase(Locale.ROOT).trim();
            for (Item it : items) {
                boolean inGroup = group[0] == null || it.group == null || group[0].equals(it.group);
                boolean match = q.isEmpty() || it.group == null
                        || (it.title + " " + it.group).toLowerCase(Locale.ROOT).contains(q);
                if (inGroup && match) {
                    shown.add(it);
                }
            }
            adapter.notifyDataSetChanged();
        };

        LinearLayout top = Ui.row(a);
        TextView heading = Ui.label(a, title, 20, Ui.TEXT);
        heading.setPadding(12, 0, 12, 0);
        top.addView(heading, Ui.lp(-2, -1, 0));
        boolean search = items.size() >= SEARCH_FROM;
        if (search) {
            EditText field = new EditText(a);
            field.setSingleLine(true);
            field.setHint("Search");
            field.setTextSize(20);
            field.setTextColor(Ui.TEXT);
            field.setHintTextColor(Ui.DIM);
            field.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                }

                @Override
                public void afterTextChanged(Editable s) {
                    query[0] = s.toString();
                    filter.run();
                }
            });
            top.addView(field, Ui.lp(0, -1, 1));
        } else {
            top.addView(new View(a), Ui.lp(0, -1, 1));
        }
        top.addView(Ui.button(a, "Cancel", v -> d.dismiss()), Ui.lp(2 * Ui.TOUCH, -1, 0));
        root.addView(top, new LinearLayout.LayoutParams(-1, Ui.TOUCH + 8));

        List<String> groups = new ArrayList<>();
        for (Item it : items) {
            if (it.group != null && !groups.contains(it.group)) {
                groups.add(it.group);
            }
        }
        if (search && groups.size() > 1) {
            LinearLayout chips = Ui.row(a);
            List<Button> buttons = new ArrayList<>();
            for (int i = -1; i < groups.size(); i++) {
                final String g = i < 0 ? null : groups.get(i);
                Button b = Ui.button(a, g == null ? "All" : g, null);
                b.setTextSize(18);
                b.setPadding(20, 0, 20, 0);
                b.setSelected(g == null);
                b.setOnClickListener(v -> {
                    group[0] = g;
                    for (Button o : buttons) {
                        o.setSelected(o == b);
                    }
                    filter.run();
                });
                buttons.add(b);
                chips.addView(b, Ui.lp(-2, -1, 0));
            }
            HorizontalScrollView scroll = new HorizontalScrollView(a);
            scroll.setHorizontalScrollBarEnabled(false);
            scroll.addView(chips, new ViewGroup.LayoutParams(-2, -1));
            root.addView(scroll, new LinearLayout.LayoutParams(-1, Ui.TOUCH + 8));
        }

        ListView list = new ListView(a);
        list.setBackground(Ui.box(Ui.PANEL));
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, v, pos, id) -> {
            Item it = shown.get(pos);
            d.dismiss();
            pick.picked(it);
        });
        root.addView(list, Ui.lp(-1, 0, 1));
        d.setContentView(root);
        d.show();
    }
}
