package com.example.grocery.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.grocery.R;
import com.example.grocery.data.DataStore;
import com.example.grocery.data.Recipe;

import java.util.ArrayList;
import java.util.List;

/** Create (no id) or edit (with id) a recipe. */
public class RecipeEditFragment extends Fragment {

    private static final String ARG_ID = "id";

    public static RecipeEditFragment newInstance(@Nullable String recipeId) {
        RecipeEditFragment f = new RecipeEditFragment();
        Bundle b = new Bundle();
        b.putString(ARG_ID, recipeId);
        f.setArguments(b);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_recipe_edit, container, false);
        DataStore store = DataStore.get(requireContext());
        String recipeId = requireArguments().getString(ARG_ID);

        TextView heading = v.findViewById(R.id.heading);
        EditText name = v.findViewById(R.id.input_name);
        EditText ingredients = v.findViewById(R.id.input_ingredients);
        EditText instructions = v.findViewById(R.id.input_instructions);

        Recipe r = recipeId != null ? store.getRecipe(recipeId) : null;
        if (r != null && savedInstanceState == null) {
            heading.setText("Edit recipe");
            name.setText(r.name);
            ingredients.setText(android.text.TextUtils.join("\n", r.ingredients));
            instructions.setText(r.instructions);
        }

        v.findViewById(R.id.btn_save).setOnClickListener(x -> {
            String n = name.getText().toString().trim();
            if (n.isEmpty()) {
                name.setError("Give the recipe a name");
                return;
            }
            List<String> list = new ArrayList<>();
            for (String line : ingredients.getText().toString().split("\n")) {
                String t = line.trim();
                if (!t.isEmpty()) list.add(t);
            }
            String servings = r != null ? r.servings : "";
            store.saveRecipe(recipeId, n, servings, list,
                    instructions.getText().toString().trim());
            Toast.makeText(requireContext(), "Recipe saved", Toast.LENGTH_SHORT).show();
            getParentFragmentManager().popBackStack();
        });
        return v;
    }
}
