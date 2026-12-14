package org.od9.bootjob;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.system.Os;
import android.system.StructStat;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class Phenotype {
    static final String DB = "/data/data/com.google.android.gms/databases/phenotype.db";
    private static final String[][] COLUMNS = {
        {"experiment_state_id", "INTEGER NOT NULL DEFAULT -1"},
        {"flags_content", "BLOB"},
        {"experiment_token", "BLOB"},
        {"server_token", "TEXT NOT NULL DEFAULT ''"},
        {"serving_version", "INTEGER NOT NULL DEFAULT 0"},
    };
    private static final String[] SIDE_FILES = {"", "-wal", "-shm", "-journal"};

    private Phenotype() {
    }

    static String run(String path) throws Exception {
        if (!new File(path).isFile()) {
            return "no database at " + path;
        }
        StructStat st = Os.stat(path);
        byte[] label = Os.getxattr(path, "security.selinux");

        int flags = SQLiteDatabase.OPEN_READWRITE | SQLiteDatabase.NO_LOCALIZED_COLLATORS;
        if (isWal(path)) {
            flags |= SQLiteDatabase.ENABLE_WRITE_AHEAD_LOGGING;
        }
        List<String> added = new ArrayList<>();
        SQLiteDatabase db = SQLiteDatabase.openDatabase(path, null, flags);
        try {
            Set<String> have = new HashSet<>();
            try (Cursor c = db.rawQuery("PRAGMA table_info(config_packages)", null)) {
                while (c.moveToNext()) {
                    have.add(c.getString(1));
                }
            }
            if (!have.contains("committed_experiment_state_id")) {
                return "config_packages has no committed_experiment_state_id; left unchanged";
            }
            if (have.contains("experiment_state_id")) {
                return "config_packages already has experiment_state_id; left unchanged";
            }
            db.beginTransaction();
            try {
                for (String[] col : COLUMNS) {
                    if (!have.contains(col[0])) {
                        db.execSQL("ALTER TABLE config_packages ADD COLUMN " + col[0] + " " + col[1]);
                        added.add(col[0]);
                    }
                }
                db.execSQL("UPDATE config_packages"
                        + " SET experiment_state_id = IFNULL(committed_experiment_state_id, -1)");
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        } finally {
            db.close();
            // Files SQLite created as root must stay readable by Play services.
            for (String s : SIDE_FILES) {
                String p = path + s;
                if (new File(p).exists()) {
                    Os.chown(p, st.st_uid, st.st_gid);
                    Os.chmod(p, st.st_mode & 0777);
                    Os.setxattr(p, "security.selinux", label, 0);
                }
            }
        }
        return "added " + String.join(", ", added);
    }

    private static boolean isWal(String path) throws IOException {
        byte[] header = new byte[20];
        try (FileInputStream in = new FileInputStream(path)) {
            return in.read(header) == header.length && header[18] == 2 && header[19] == 2;
        }
    }
}
