package com.cl.myapplication.databinding;
import com.cl.myapplication.R;
import com.cl.myapplication.BR;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import android.view.View;
@SuppressWarnings("unchecked")
public class ActivityMultiSerialBindingImpl extends ActivityMultiSerialBinding  {

    @Nullable
    private static final androidx.databinding.ViewDataBinding.IncludedLayouts sIncludes;
    @Nullable
    private static final android.util.SparseIntArray sViewsWithIds;
    static {
        sIncludes = null;
        sViewsWithIds = new android.util.SparseIntArray();
        sViewsWithIds.put(R.id.layout_bottom_nav, 1);
        sViewsWithIds.put(R.id.nav_monitor, 2);
        sViewsWithIds.put(R.id.tv_nav_monitor, 3);
        sViewsWithIds.put(R.id.nav_sniffer, 4);
        sViewsWithIds.put(R.id.tv_nav_sniffer, 5);
        sViewsWithIds.put(R.id.nav_setting, 6);
        sViewsWithIds.put(R.id.tv_nav_setting, 7);
        sViewsWithIds.put(R.id.page_monitor, 8);
        sViewsWithIds.put(R.id.btn_refresh_ports, 9);
        sViewsWithIds.put(R.id.spinner_device_1, 10);
        sViewsWithIds.put(R.id.btn_open_1, 11);
        sViewsWithIds.put(R.id.cb_hex_recv_1, 12);
        sViewsWithIds.put(R.id.btn_clear_1, 13);
        sViewsWithIds.put(R.id.cb_hex_send_1, 14);
        sViewsWithIds.put(R.id.et_send_1, 15);
        sViewsWithIds.put(R.id.btn_send_1, 16);
        sViewsWithIds.put(R.id.tv_data_1, 17);
        sViewsWithIds.put(R.id.spinner_device_2, 18);
        sViewsWithIds.put(R.id.btn_open_2, 19);
        sViewsWithIds.put(R.id.cb_hex_recv_2, 20);
        sViewsWithIds.put(R.id.btn_clear_2, 21);
        sViewsWithIds.put(R.id.cb_hex_send_2, 22);
        sViewsWithIds.put(R.id.et_send_2, 23);
        sViewsWithIds.put(R.id.btn_send_2, 24);
        sViewsWithIds.put(R.id.tv_data_2, 25);
        sViewsWithIds.put(R.id.page_sniffer, 26);
        sViewsWithIds.put(R.id.page_setting, 27);
    }
    // views
    @NonNull
    private final android.widget.RelativeLayout mboundView0;
    // variables
    // values
    // listeners
    // Inverse Binding Event Handlers

    public ActivityMultiSerialBindingImpl(@Nullable androidx.databinding.DataBindingComponent bindingComponent, @NonNull View root) {
        this(bindingComponent, root, mapBindings(bindingComponent, root, 28, sIncludes, sViewsWithIds));
    }
    private ActivityMultiSerialBindingImpl(androidx.databinding.DataBindingComponent bindingComponent, View root, Object[] bindings) {
        super(bindingComponent, root, 0
            , (android.widget.Button) bindings[13]
            , (android.widget.Button) bindings[21]
            , (android.widget.Button) bindings[11]
            , (android.widget.Button) bindings[19]
            , (android.widget.Button) bindings[9]
            , (android.widget.Button) bindings[16]
            , (android.widget.Button) bindings[24]
            , (android.widget.CheckBox) bindings[12]
            , (android.widget.CheckBox) bindings[20]
            , (android.widget.CheckBox) bindings[14]
            , (android.widget.CheckBox) bindings[22]
            , (android.widget.EditText) bindings[15]
            , (android.widget.EditText) bindings[23]
            , (android.widget.LinearLayout) bindings[1]
            , (android.widget.LinearLayout) bindings[2]
            , (android.widget.LinearLayout) bindings[6]
            , (android.widget.LinearLayout) bindings[4]
            , (android.widget.LinearLayout) bindings[8]
            , (android.widget.RelativeLayout) bindings[27]
            , (android.widget.RelativeLayout) bindings[26]
            , (android.widget.Spinner) bindings[10]
            , (android.widget.Spinner) bindings[18]
            , (android.widget.TextView) bindings[17]
            , (android.widget.TextView) bindings[25]
            , (android.widget.TextView) bindings[3]
            , (android.widget.TextView) bindings[7]
            , (android.widget.TextView) bindings[5]
            );
        this.mboundView0 = (android.widget.RelativeLayout) bindings[0];
        this.mboundView0.setTag(null);
        setRootTag(root);
        // listeners
        invalidateAll();
    }

    @Override
    public void invalidateAll() {
        synchronized(this) {
                mDirtyFlags = 0x1L;
        }
        requestRebind();
    }

    @Override
    public boolean hasPendingBindings() {
        synchronized(this) {
            if (mDirtyFlags != 0) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean setVariable(int variableId, @Nullable Object variable)  {
        boolean variableSet = true;
            return variableSet;
    }

    @Override
    protected boolean onFieldChange(int localFieldId, Object object, int fieldId) {
        switch (localFieldId) {
        }
        return false;
    }

    @Override
    protected void executeBindings() {
        long dirtyFlags = 0;
        synchronized(this) {
            dirtyFlags = mDirtyFlags;
            mDirtyFlags = 0;
        }
        // batch finished
    }
    // Listener Stub Implementations
    // callback impls
    // dirty flag
    private  long mDirtyFlags = 0xffffffffffffffffL;
    /* flag mapping
        flag 0 (0x1L): null
    flag mapping end*/
    //end
}