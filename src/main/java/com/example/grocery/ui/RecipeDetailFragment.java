package com.example.grocery.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.grocery.MainActivity;
import com.example.grocery.R;
import com.example.grocery.data.DataStore;
import com.example.grocery.data.Recipe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RecipeDetailFragment extends Fragment implements DataStore.Listener {

    private static final String ARG_ID = "id";

    public static RecipeDetailFragment newInstance(String recipeId) {
        RecipeDetailFragment f = new RecipeDetailFragment();
        Bundle b = new Bundle();
        b.putString(ARG_ID, recipeId);
        f.setArguments(b);
        return f;
    }

    private DataStore store;
    private String recipeId;
    private TextView title, servings, instructions;
    private LinearLayout ingredientsBox;
    private boolean closing;
    private List<String> currentIngredients = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_recipe_detail, container, false);
        store = DataStore.get(requireContext());
        recipeId = requireArguments().getString(ARG_ID);

        title = v.findViewById(R.id.title);
        servings = v.findViewById(R.id.servings);
        instructions = v.findViewById(R.id.instructions);
        ingredientsBox = v.findViewById(R.id.ingredients);

        v.findViewById(R.id.btn_add_all).setOnClickListener(x -> addToMain(currentIngredients));
        v.findViewById(R.id.btn_edit).setOnClickListener(x ->
                ((MainActivity) requireActivity()).openFragment(RecipeEditFragment.newInstance(recipeId)));
        v.findViewById(R.id.btn_delete).setOnClickListener(x ->
                Dialogs.confirm(requireContext(), "Delete recipe?",
                        "It will be removed for both of you.", "Delete", () -> store.deleteRecipe(recipeId)));
        return v;
    }

    private void addToMain(List<String> ingredients) {
        int added = store.addIngredientsToMain(ingredients);
        String msg;
        if (added == 0) msg = "Already on your main list";
        else if (added == 1) msg = "Added to your main list";
        else msg = "Added " + added + " items to your main list";
        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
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
        Recipe r = store.getRecipe(recipeId);
        if (r == null) {
            if (!closing && isAdded()) {
                closing = true;
                getParentFragmentManager().popBackStack();
            }
            return;
        }
        title.setText(r.name);
        servings.setText(r.servings.isEmpty() ? "" : "Serves " + r.servings);
        servings.setVisibility(r.servings.isEmpty() ? View.GONE : View.VISIBLE);
        instructions.setText(r.instructions.isEmpty() ? "No instructions added." : r.instructions);
        currentIngredients = new ArrayList<>(r.ingredients);

        ingredientsBox.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (String ing : r.ingredients) {
            View row = inflater.inflate(R.layout.item_ingredient, ingredientsBox, false);
            ((TextView) row.findViewById(R.id.text)).setText(ing);
            row.setOnClickListener(x -> addToMain(Collections.singletonList(ing)));
            ingredientsBox.addView(row);
        }
    }
}
