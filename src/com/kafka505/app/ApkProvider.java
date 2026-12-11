package com.kafka505.app;
import android.content.*;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

// Minimal FileProvider equivalent (androidx is not available in this build):
// serves only the downloaded update APK from the app cache directory.
public class ApkProvider extends ContentProvider {
    @Override public boolean onCreate(){ return true; }
    private File fileFor(Uri uri){
        String name=uri.getLastPathSegment();
        if(name==null||name.contains("/")||name.contains("..")) name="Glom-update.apk";
        return new File(getContext().getCacheDir(), name);
    }
    @Override public ParcelFileDescriptor openFile(Uri uri,String mode) throws FileNotFoundException{
        return ParcelFileDescriptor.open(fileFor(uri), ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public String getType(Uri uri){ return "application/vnd.android.package-archive"; }
    @Override public Cursor query(Uri uri,String[] proj,String sel,String[] args,String sort){
        File f=fileFor(uri);
        MatrixCursor c=new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE});
        c.addRow(new Object[]{f.getName(), f.length()});
        return c;
    }
    @Override public Uri insert(Uri uri,ContentValues v){ throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri,String s,String[] a){ return 0; }
    @Override public int update(Uri uri,ContentValues v,String s,String[] a){ return 0; }
}
