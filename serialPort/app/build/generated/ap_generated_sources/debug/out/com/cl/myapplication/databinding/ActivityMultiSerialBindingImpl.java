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
        sViewsWithIds.put(R.id.btn_refresh_ports, 1);
        sViewsWithIds.put(R.id.spinner_device_1, 2);
        sViewsWithIds.put(R.id.btn_open_1, 3);
        sViewsWithIds.put(R.id.cb_hex_send_1, 4);
        sViewsWithIds.put(R.id.btn_send_1, 5);
        sViewsWithIds.put(R.id.et_send_1, 6);
        sViewsWithIds.put(R.id.cb_hex_recv_1, 7);
        sViewsWithIds.put(R.id.btn_clear_1, 8);
        sViewsWithIds.put(R.id.tv_data_1, 9);
        sViewsWithIds.put(R.id.spinner_device_2, 10);
        sViewsWithIds.put(R.id.btn_open_2, 11);
        sViewsWithIds.put(R.id.cb_hex_send_2, 12);
        sViewsWithIds.put(R.id.btn_send_2, 13);
        sViewsWithIds.put(R.id.et_send_2, 14);
        sViewsWithIds.put(R.id.cb_hex_recv_2, 15);
        sViewsWithIds.put(R.id.btn_clear_2, 16);
        sViewsWithIds.put(R.id.tv_data_2, 17);
    }
    // views
    @NonNull
    private final android.widget.LinearLayout mboundView0;
    // variables
    // values
    // listeners
    // Inverse Binding Event Handlers

    public ActivityMultiSerialBindingImpl(@Nullable androidx.databinding.DataBindingComponent bindingComponent, @NonNull View root) {
        this(bindingComponent, root, mapBindings(bindingComponent, root, 18, sIncludes, sViewsWithIds));
    }
    private ActivityMultiSerialBindingImpl(androidx.databinding.DataBindingComponent bindingComponent, View root, Object[] bindings) {
        super(bindingComponent, root, 0
            , (android.widget.Button) bindings[8]
            , (android.widget.Button) bindings[16]
            , (android.widget.Button) bindings[3]
            , (android.widget.Button) bindings[11]
            , (android.widget.Button) bindings[1]
            , (android.widget.Button) bindings[5]
            , (android.widget.Button) bindings[13]
            , (android.widget.CheckBox) bindings[7]
            , (android.widget.CheckBox) bindings[15]
            , (android.widget.CheckBox) bindings[4]
            , (android.widget.CheckBox) bindings[12]
            , (android.widget.EditText) bindings[6]
            , (android.widget.EditText) bindings[14]
            , (android.widget.Spinner) bindings[2]
            , (android.widget.Spinner) bindings[10]
            , (android.widget.TextView) bindings[9]
            , (android.widget.TextView) bindings[17]
            );
        this.mboundView0 = (android.widget.LinearLayout) bindings[0];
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