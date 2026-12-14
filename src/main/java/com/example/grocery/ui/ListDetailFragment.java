package com.example.grocery.ui;

import android.graphics.Paint;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.grocery.R;
import com.example.grocery.data.DataStore;
import com.example.grocery.data.ListItem;
import com.example.grocery.data.ShoppingList;

import java.util.ArrayList;
import java.util.List;

/** One shopping list: tick items (strikethrough), edit, swipe to delete, add new ones. */
public class ListDetailFragment extends Fragment implements DataStore.Listener {

    private static final String ARG_ID = "id";

    public static ListDetailFragment newInstance(String listId) {
        ListDetailFragment f = new ListDetailFragment();
        Bundle b = new Bundle();
        b.putString(ARG_ID, listId);
        f.setArguments(b);
        return f;
    }

    private DataStore store;
    private String listId;
    private TextView title, empty;
    private RecyclerView recycler;
    private EditText input;
    private ItemsAdapter adapter;
    private boolean scrollToEnd;
    private boolean closing;
    private boolean isMain;
    private String currentName = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_list_detail, container, false);
        store = DataStore.get(requireContext());
        listId = requireArguments().getString(ARG_ID);

        title = v.findViewById(R.id.title);
        empty = v.findViewById(R.id.empty);
        recycler = v.findViewById(R.id.recycler);
        input = v.findViewById(R.id.input);

        adapter = new ItemsAdapter(new ItemsAdapter.Callbacks() {
            @Override
            public void onToggle(ListItem item, boolean checked) {
                store.setItemChecked(listId, item.id, checked);
            }

            @Override
            public void onEdit(ListItem item) {
                Dialogs.prompt(requireContext(), "Edit item", "Item", item.text, "Save",
                        text -> store.editItem(listId, item.id, text));
            }
        });
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);

        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override
            public boolean onMove(@NonNull RecyclerView r, @NonNull RecyclerView.ViewHolder vh,
                                  @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int direction) {
                ListItem it = adapter.itemAt(vh.getBindingAdapterPosition());
                if (it != null) store.deleteItem(listId, it.id);
                else adapter.notifyDataSetChanged();
            }
        }).attachToRecyclerView(recycler);

        v.findViewById(R.id.btn_add).setOnClickListener(x -> addFromInput());
        input.setOnEditorActionListener((tv, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                addFromInput();
                return true;
            }
            return false;
        });

        title.setOnClickListener(x -> rename());
        v.findViewById(R.id.btn_more).setOnClickListener(this::showMenu);
        return v;
    }

    private void addFromInput() {
        String t = input.getText().toString().trim();
        if (t.isEmpty()) return;
        scrollToEnd = true;
        input.setText("");
        store.addItem(listId, t);
    }

    private void rename() {
        Dialogs.prompt(requireContext(), "Rename list", "List name", currentName, "Save",
                name -> store.renameList(listId, name));
    }

    private void showMenu(View anchor) {
        PopupMenu menu = new PopupMenu(requireContext(), anchor);
        menu.getMenu().add(0, 1, 0, "Rename list");
        menu.getMenu().add(0, 2, 1, "Clear ticked items");
        if (!isMain) menu.getMenu().add(0, 3, 2, "Delete list");
        menu.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1:
                    rename();
                    return true;
                case 2:
                    store.clearChecked(listId);
                    return true;
                case 3:
                    Dialogs.confirm(requireContext(), "Delete list?",
                            "\"" + currentName + "\" will be removed for both of you.", "Delete",
                            () -> store.deleteList(listId));
                    return true;
                default:
                    return false;
            }
        });
        menu.show();
    }

    @Override
    public void onStart() {
        super.onStart();
        store.addListener(this);
        onDataChanged();
    }

    @Override
    public void onStop() {
        super.onStop();
        store.removeListener(this);
    }

    @Override
    public void onDataChanged() {
        ShoppingList l = store.getList(listId);
        if (l == null) {
            // deleted (maybe by the other person): leave this screen
            if (!closing && isAdded()) {
                closing = true;
                getParentFragmentManager().popBackStack();
            }
            return;
        }
        currentName = l.name;
        isMain = l.isMain();
        title.setText(l.name);
        List<ListItem> items = l.visibleItems();
        adapter.submit(items);
        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        if (scrollToEnd && !items.isEmpty()) {
            scrollToEnd = false;
            recycler.post(() -> recycler.scrollToPosition(adapter.getItemCount() - 1));
        }
    }

    // ------------------------------------------------------------------ adapter

    static class ItemsAdapter extends RecyclerView.Adapter<ItemsAdapter.VH> {
        interface Callbacks {
            void onToggle(ListItem item, boolean checked);
            void onEdit(ListItem item);
        }

        private final List<ListItem> items = new ArrayList<>();
        private final Callbacks cb;

        ItemsAdapter(Callbacks cb) { this.cb = cb; }

        ListItem itemAt(int pos) {
            return pos >= 0 && pos < items.size() ? items.get(pos) : null;
        }

        void submit(List<ListItem> next) {
            final List<ListItem> old = new ArrayList<>(items);
            DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
                @Override public int getOldListSize() { return old.size(); }
                @Override public int getNewListSize() { return next.size(); }

                @Override
                public boolean areItemsTheSame(int o, int n) {
                    return old.get(o).id.equals(next.get(n).id);
                }

                @Override
                public boolean areContentsTheSame(int o, int n) {
                    ListItem a = old.get(o), b = next.get(n);
                    return a.text.equals(b.text) && a.checked == b.checked;
                }
            });
            items.clear();
            items.addAll(next);
            diff.dispatchUpdatesTo(this);
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_list_entry, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            ListItem it = items.get(position);
            h.text.setText(it.text);
            h.check.setChecked(it.checked);
            if (it.checked) h.text.setPaintFlags(h.text.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            else h.text.setPaintFlags(h.text.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
            h.text.setAlpha(it.checked ? 0.55f : 1f);

            View.OnClickListener toggle = v -> {
                int pos = h.getBindingAdapterPosition();
                ListItem cur = itemAt(pos);
                if (cur != null) cb.onToggle(cur, !cur.checked);
            };
            h.itemView.setOnClickListener(toggle);
            h.check.setOnClickListener(toggle);
            h.edit.setOnClickListener(v -> {
                ListItem cur = itemAt(h.getBindingAdapterPosition());
                if (cur != null) cb.onEdit(cur);
            });
        }

        @Override
        public int getItemCount() { return items.size(); }

        static class VH extends RecyclerView.ViewHolder {
            final CheckBox check;
            final TextView text;
            final View edit;

            VH(@NonNull View v) {
                super(v);
                check = v.findViewById(R.id.check);
                text = v.findViewById(R.id.text);
                edit = v.findViewById(R.id.btn_edit);
            }
        }
    }
}
