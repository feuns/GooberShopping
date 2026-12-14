package com.example.grocery.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.grocery.R;
import com.example.grocery.data.DataStore;
import com.example.grocery.data.Receipt;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class ReceiptsFragment extends Fragment implements DataStore.Listener {

    private DataStore store;
    private ReceiptsAdapter adapter;
    private View empty;

    private Uri cameraUri;

    private final ActivityResultLauncher<Uri> cameraLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (Boolean.TRUE.equals(success) && cameraUri != null) {
                    importImage(cameraUri);
                }
            });

    private final ActivityResultLauncher<String> galleryPicker =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) importImage(uri);
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_receipts, container, false);
        store = DataStore.get(requireContext());
        empty = v.findViewById(R.id.empty);

        RecyclerView recycler = v.findViewById(R.id.recycler);
        recycler.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        adapter = new ReceiptsAdapter(store, new ReceiptsAdapter.Callbacks() {
            @Override
            public void onOpen(Receipt r) {
                showFull(r);
            }

            @Override
            public void onHold(Receipt r, View anchor) {
                anchor.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                ReactionBar.show(anchor, r.emoji, emoji -> store.setReceiptEmoji(r.id, emoji));
            }

            @Override
            public void onDelete(Receipt r) {
                Dialogs.confirm(requireContext(), "Delete receipt?",
                        "It will be removed for both of you.", "Delete", () -> store.deleteReceipt(r.id));
            }
        });
        recycler.setAdapter(adapter);

        v.findViewById(R.id.fab_add).setOnClickListener(x -> showAddReceiptDialog());
        return v;
    }

    private void showAddReceiptDialog() {
        CharSequence[] options = new CharSequence[]{
                getString(R.string.take_photo),
                getString(R.string.choose_from_gallery)
        };
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.add_receipt)
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        launchCamera();
                    } else {
                        galleryPicker.launch("image/*");
                    }
                })
                .show();
    }

    private void launchCamera() {
        try {
            File tempFile = new File(requireContext().getCacheDir(), "receipt_temp.jpg");
            cameraUri = FileProvider.getUriForFile(
                    requireContext(),
                    requireContext().getPackageName() + ".fileprovider",
                    tempFile
            );
            cameraLauncher.launch(cameraUri);
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Could not open camera", Toast.LENGTH_SHORT).show();
        }
    }

    private void importImage(Uri uri) {
        final Context app = requireContext().getApplicationContext();
        Toast.makeText(app, "Saving receipt…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                byte[] jpeg = ImageUtil.compress(app, uri);
                store.addReceipt(jpeg);
            } catch (Exception e) {
                new Handler(Looper.getMainLooper()).post(() ->
                        Toast.makeText(app, "Couldn't read that image", Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

    private void showFull(Receipt r) {
        File f = store.imageFile(r.imageName);
        if (!f.exists()) return;
        Dialog d = new Dialog(requireContext(), android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        ImageView iv = new ImageView(requireContext());
        iv.setBackgroundColor(Color.BLACK);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setImageBitmap(BitmapFactory.decodeFile(f.getAbsolutePath()));
        iv.setOnClickListener(x -> d.dismiss());
        d.setContentView(iv);
        d.show();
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
        List<Receipt> receipts = store.getReceipts();
        adapter.submit(receipts);
        empty.setVisibility(receipts.isEmpty() ? View.VISIBLE : View.GONE);
    }

    // ------------------------------------------------------------------ adapter

    static class ReceiptsAdapter extends RecyclerView.Adapter<ReceiptsAdapter.VH> {
        interface Callbacks {
            void onOpen(Receipt r);
            void onHold(Receipt r, View anchor);
            void onDelete(Receipt r);
        }

        private final List<Receipt> receipts = new ArrayList<>();
        private final DataStore store;
        private final Callbacks cb;

        ReceiptsAdapter(DataStore store, Callbacks cb) {
            this.store = store;
            this.cb = cb;
        }

        void submit(List<Receipt> next) {
            receipts.clear();
            receipts.addAll(next);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_receipt, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            Receipt r = receipts.get(position);
            File f = store.imageFile(r.imageName);
            if (f.exists()) ImageUtil.load(f, h.image, 600);
            else {
                h.image.setTag(null);
                h.image.setImageDrawable(null);
            }
            h.date.setText(DateFormat.getMediumDateFormat(h.itemView.getContext()).format(new Date(r.createdAt)));
            if (r.isPaid()) {
                h.emoji.setText(r.emoji);
                h.emoji.setVisibility(View.VISIBLE);
            } else {
                h.emoji.setVisibility(View.GONE);
            }
            h.itemView.setOnClickListener(v -> cb.onOpen(r));
            h.itemView.setOnLongClickListener(v -> {
                cb.onHold(r, v);
                return true;
            });
            h.delete.setOnClickListener(v -> cb.onDelete(r));
        }

        @Override
        public int getItemCount() { return receipts.size(); }

        static class VH extends RecyclerView.ViewHolder {
            final ImageView image;
            final TextView date, emoji;
            final View delete;

            VH(@NonNull View v) {
                super(v);
                image = v.findViewById(R.id.image);
                date = v.findViewById(R.id.date);
                emoji = v.findViewById(R.id.emoji);
                delete = v.findViewById(R.id.btn_delete);
            }
        }
    }
}
