package com.example.grocery.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.grocery.MainActivity;
import com.example.grocery.R;
import com.example.grocery.data.DataStore;
import com.example.grocery.data.Recipe;

import java.util.ArrayList;
import java.util.List;

public class RecipesFragment extends Fragment implements DataStore.Listener {

    private DataStore store;
    private RecipesAdapter adapter;
    private View empty;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_recipes, container, false);
        store = DataStore.get(requireContext());
        empty = v.findViewById(R.id.empty);

        RecyclerView recycler = v.findViewById(R.id.recycler);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new RecipesAdapter(r ->
                ((MainActivity) requireActivity()).openFragment(RecipeDetailFragment.newInstance(r.id)));
        recycler.setAdapter(adapter);

        v.findViewById(R.id.fab_add).setOnClickListener(x ->
                ((MainActivity) requireActivity()).openFragment(RecipeEditFragment.newInstance(null)));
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
        List<Recipe> recipes = store.getRecipes();
        adapter.submit(recipes);
        empty.setVisibility(recipes.isEmpty() ? View.VISIBLE : View.GONE);
    }

    static class RecipesAdapter extends RecyclerView.Adapter<RecipesAdapter.VH> {
        interface OnOpen {
            void open(Recipe r);
        }

        private final List<Recipe> recipes = new ArrayList<>();
        private final OnOpen onOpen;

        RecipesAdapter(OnOpen onOpen) { this.onOpen = onOpen; }

        void submit(List<Recipe> next) {
            recipes.clear();
            recipes.addAll(next);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_recipe, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            Recipe r = recipes.get(position);
            h.name.setText(r.name);
            int n = r.ingredients.size();
            String info = n + (n == 1 ? " ingredient" : " ingredients");
            if (!r.servings.isEmpty()) info += " · serves " + r.servings;
            h.info.setText(info);
            h.itemView.setOnClickListener(v -> onOpen.open(r));
        }

        @Override
        public int getItemCount() { return recipes.size(); }

        static class VH extends RecyclerView.ViewHolder {
            final TextView name, info;

            VH(@NonNull View v) {
                super(v);
                name = v.findViewById(R.id.name);
                info = v.findViewById(R.id.info);
            }
        }
    }
}
