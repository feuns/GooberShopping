package com.example.grocery.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.grocery.MainActivity;
import com.example.grocery.R;
import com.example.grocery.data.DataStore;
import com.example.grocery.data.ListItem;
import com.example.grocery.data.ShoppingList;

import java.util.ArrayList;
import java.util.List;

public class HomeFragment extends Fragment implements DataStore.Listener {

    private DataStore store;
    private ListsAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_home, container, false);
        store = DataStore.get(requireContext());

        RecyclerView recycler = v.findViewById(R.id.recycler);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new ListsAdapter(new ListsAdapter.Callbacks() {
            @Override
            public void onOpen(ShoppingList l) {
                ((MainActivity) requireActivity()).openFragment(ListDetailFragment.newInstance(l.id));
            }

            @Override
            public void onLongPress(ShoppingList l) {
                if (l.isMain()) {
                    Toast.makeText(requireContext(), "The main list can't be deleted", Toast.LENGTH_SHORT).show();
                    return;
                }
                Dialogs.confirm(requireContext(), "Delete list?",
                        "\"" + l.name + "\" will be removed for both of you.", "Delete",
                        () -> store.deleteList(l.id));
            }
        });
        recycler.setAdapter(adapter);

        v.findViewById(R.id.fab_new).setOnClickListener(x ->
                Dialogs.prompt(requireContext(), "New shopping list", "List name", "", "Create", name -> {
                    ShoppingList l = store.createList(name);
                    ((MainActivity) requireActivity()).openFragment(ListDetailFragment.newInstance(l.id));
                }));
        return v;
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
        adapter.submit(store.getLists());
    }

    // ------------------------------------------------------------------ adapter

    static class ListsAdapter extends RecyclerView.Adapter<ListsAdapter.VH> {
        interface Callbacks {
            void onOpen(ShoppingList l);
            void onLongPress(ShoppingList l);
        }

        private final List<ShoppingList> lists = new ArrayList<>();
        private final Callbacks cb;

        ListsAdapter(Callbacks cb) { this.cb = cb; }

        void submit(List<ShoppingList> next) {
            lists.clear();
            lists.addAll(next);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_list, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            ShoppingList l = lists.get(position);
            int open = 0, done = 0;
            for (ListItem i : l.visibleItems()) {
                if (i.checked) done++;
                else open++;
            }
            h.name.setText(l.name);
            h.info.setText(open + " to buy · " + done + " ticked");
            h.badge.setVisibility(l.isMain() ? View.VISIBLE : View.GONE);
            h.itemView.setOnClickListener(v -> cb.onOpen(l));
            h.itemView.setOnLongClickListener(v -> {
                cb.onLongPress(l);
                return true;
            });
        }

        @Override
        public int getItemCount() { return lists.size(); }

        static class VH extends RecyclerView.ViewHolder {
            final TextView name, info, badge;

            VH(@NonNull View v) {
                super(v);
                name = v.findViewById(R.id.name);
                info = v.findViewById(R.id.info);
                badge = v.findViewById(R.id.badge);
            }
        }
    }
}
