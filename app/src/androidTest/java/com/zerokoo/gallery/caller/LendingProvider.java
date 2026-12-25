package com.zerokoo.gallery.caller;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

/** 주소의 이름에 따라 멀쩡한 사진이나 못된 것을 준다. */
public class LendingProvider extends ContentProvider {
    @NonNull
    @Override
    public ParcelFileDescriptor openFile(@NonNull Uri uri, @NonNull String mode) throws FileNotFoundException {
        String name = uri.getLastPathSegment();
        try {
            File file = new File(getContext().getCacheDir(), name);
            switch (name) {
                case "text":
                    try (OutputStream out = new FileOutputStream(file)) {
                        out.write("not a photo".getBytes());
                    }
                    break;
                case "buggy":
                    throw new IllegalStateException("this app is broken");
                case "endless":
                    // 아무것도 쓰지 않는다. 읽는 쪽은 끝없이 기다린다.
                    waiting = ParcelFileDescriptor.createPipe();
                    return waiting[0];
                case "huge":
                    if (!file.exists()) writeWhitePng(file, 30_000);
                    break;
                default:
                    if (!file.exists()) writeSmallPng(file);
            }
            return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
        } catch (IOException e) {
            throw new FileNotFoundException(e.toString());
        }
    }

    private static ParcelFileDescriptor[] waiting;

    private static void writeSmallPng(File file) throws IOException {
        Bitmap bitmap = Bitmap.createBitmap(40, 30, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(Color.GREEN);
        try (OutputStream out = new FileOutputStream(file)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    /** 파일은 작지만 다 풀면 한 변이 [side] 인 그림. 일곱 번에 나눠 담아(Adam7) 줄마다 줄이며 읽을 수 없다. */
    private static void writeWhitePng(File file, int side) throws IOException {
        try (OutputStream out = new FileOutputStream(file)) {
            out.write(new byte[] {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10});
            byte[] header = {0, 0, 0, 0, 0, 0, 0, 0, 8, 2, 0, 0, 1};
            for (int i = 0; i < 4; i++) header[i] = header[i + 4] = (byte) (side >> (24 - i * 8));
            chunk(out, "IHDR", header, header.length);
            java.io.ByteArrayOutputStream packed = new java.io.ByteArrayOutputStream();
            try (DeflaterOutputStream deflater = new DeflaterOutputStream(packed, new Deflater(1), 65536)) {
                int[][] passes = {{0, 0, 8, 8}, {4, 0, 8, 8}, {0, 4, 4, 8}, {2, 0, 4, 4}, {0, 2, 2, 4}, {1, 0, 2, 2}, {0, 1, 1, 2}};
                for (int[] p : passes) writeRows(deflater, (side - p[0] + p[2] - 1) / p[2], (side - p[1] + p[3] - 1) / p[3]);
            }
            chunk(out, "IDAT", packed.toByteArray(), packed.size());
            chunk(out, "IEND", new byte[0], 0);
        }
    }

    private static void writeRows(OutputStream out, int width, int height) throws IOException {
        byte[] row = new byte[1 + width * 3];
        java.util.Arrays.fill(row, 1, row.length, (byte) 0xFF);
        for (int y = 0; y < height; y++) out.write(row);
    }

    private static void chunk(OutputStream out, String type, byte[] data, int length) throws IOException {
        CRC32 crc = new CRC32();
        crc.update(type.getBytes());
        crc.update(data, 0, length);
        writeInt(out, length);
        out.write(type.getBytes());
        out.write(data, 0, length);
        writeInt(out, (int) crc.getValue());
    }

    private static void writeInt(OutputStream out, int value) throws IOException {
        for (int shift = 24; shift >= 0; shift -= 8) out.write(value >> shift);
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @NonNull
    @Override
    public String getType(@NonNull Uri uri) {
        return "image/png";
    }

    @Nullable
    @Override
    public Cursor query(
            @NonNull Uri uri, @Nullable String[] columns, @Nullable String selection, @Nullable String[] args, @Nullable String order) {
        return null;
    }

    @Nullable
    @Override
    public Uri insert(@NonNull Uri uri, @Nullable ContentValues values) {
        return null;
    }

    @Override
    public int delete(@NonNull Uri uri, @Nullable String selection, @Nullable String[] args) {
        return 0;
    }

    @Override
    public int update(
            @NonNull Uri uri, @Nullable ContentValues values, @Nullable String selection, @Nullable String[] args) {
        return 0;
    }
}
