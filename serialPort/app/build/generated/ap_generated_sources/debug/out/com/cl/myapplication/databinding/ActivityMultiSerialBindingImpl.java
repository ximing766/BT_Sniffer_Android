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
        sViewsWithIds.put(R.id.icon_nav_monitor, 3);
        sViewsWithIds.put(R.id.tv_nav_monitor, 4);
        sViewsWithIds.put(R.id.nav_sniffer, 5);
        sViewsWithIds.put(R.id.icon_nav_sniffer, 6);
        sViewsWithIds.put(R.id.tv_nav_sniffer, 7);
        sViewsWithIds.put(R.id.nav_setting, 8);
        sViewsWithIds.put(R.id.icon_nav_setting, 9);
        sViewsWithIds.put(R.id.tv_nav_setting, 10);
        sViewsWithIds.put(R.id.page_monitor, 11);
        sViewsWithIds.put(R.id.btn_refresh_ports, 12);
        sViewsWithIds.put(R.id.spinner_device_1, 13);
        sViewsWithIds.put(R.id.btn_open_1, 14);
        sViewsWithIds.put(R.id.cb_hex_recv_1, 15);
        sViewsWithIds.put(R.id.btn_clear_1, 16);
        sViewsWithIds.put(R.id.cb_hex_send_1, 17);
        sViewsWithIds.put(R.id.et_send_1, 18);
        sViewsWithIds.put(R.id.btn_send_1, 19);
        sViewsWithIds.put(R.id.tv_data_1, 20);
        sViewsWithIds.put(R.id.spinner_device_2, 21);
        sViewsWithIds.put(R.id.btn_open_2, 22);
        sViewsWithIds.put(R.id.cb_hex_recv_2, 23);
        sViewsWithIds.put(R.id.btn_clear_2, 24);
        sViewsWithIds.put(R.id.cb_hex_send_2, 25);
        sViewsWithIds.put(R.id.et_send_2, 26);
        sViewsWithIds.put(R.id.btn_send_2, 27);
        sViewsWithIds.put(R.id.tv_data_2, 28);
        sViewsWithIds.put(R.id.page_sniffer, 29);
        sViewsWithIds.put(R.id.page_setting, 30);
    }
    // views
    @NonNull
    private final android.widget.RelativeLayout mboundView0;
    // variables
    // values
    // listeners
    // Inverse Binding Event Handlers

    public ActivityMultiSerialBindingImpl(@Nullable androidx.databinding.DataBindingComponent bindingComponent, @NonNull View root) {
        this(bindingComponent, root, mapBindings(bindingComponent, root, 31, sIncludes, sViewsWithIds));
    }
    private ActivityMultiSerialBindingImpl(androidx.databinding.DataBindingComponent bindingComponent, View root, Object[] bindings) {
        super(bindingComponent, root, 0
            , (android.widget.Button) bindings[16]
            , (android.widget.Button) bindings[24]
            , (android.widget.Button) bindings[14]
            , (android.widget.Button) bindings[22]
            , (android.widget.Button) bindings[12]
            , (android.widget.Button) bindings[19]
            , (android.widget.Button) bindings[27]
            , (android.widget.CheckBox) bindings[15]
            , (android.widget.CheckBox) bindings[23]
            , (android.widget.CheckBox) bindings[17]
            , (android.widget.CheckBox) bindings[25]
            , (android.widget.EditText) bindings[18]
            , (android.widget.EditText) bindings[26]
            , (android.widget.ImageView) bindings[3]
            , (android.widget.ImageView) bindings[9]
            , (android.widget.ImageView) bindings[6]
            , (android.widget.LinearLayout) bindings[1]
            , (android.widget.LinearLayout) bindings[2]
            , (android.widget.LinearLayout) bindings[8]
            , (android.widget.LinearLayout) bindings[5]
            , (android.widget.LinearLayout) bindings[11]
            , (android.widget.RelativeLayout) bindings[30]
            , (android.widget.RelativeLayout) bindings[29]
            , (android.widget.Spinner) bindings[13]
            , (android.widget.Spinner) bindings[21]
            , (android.widget.TextView) bindings[20]
            , (android.widget.TextView) bindings[28]
            , (android.widget.TextView) bindings[4]
            , (android.widget.TextView) bindings[10]
            , (android.widget.TextView) bindings[7]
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