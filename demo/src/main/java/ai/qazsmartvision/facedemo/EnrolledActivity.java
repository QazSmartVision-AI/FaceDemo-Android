package ai.qazsmartvision.facedemo;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Grid of enrolled people with their face thumbnails. */
public final class EnrolledActivity extends AppCompatActivity {
    private final List<Person> people = new ArrayList<>();
    private final Map<String, Bitmap> thumbnails = new HashMap<>();
    private final Adapter adapter = new Adapter();
    private View empty;
    private MaterialToolbar toolbar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_enrolled);
        toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(view -> finish());
        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.delete_all) {
                confirmDeleteAll();
                return true;
            }
            return false;
        });
        empty = findViewById(R.id.empty);
        RecyclerView grid = findViewById(R.id.grid);
        grid.setLayoutManager(new GridLayoutManager(this, 2));
        grid.setAdapter(adapter);
        reload();
    }

    private void reload() {
        FaceDemoApp app = FaceDemoApp.from(this);
        app.worker().execute(() -> {
            List<Person> loaded = app.store().people();
            Map<String, Bitmap> thumbs = new HashMap<>();
            for (Person person : loaded) {
                Bitmap thumb = BitmapFactory.decodeFile(person.thumbnail.getPath());
                if (thumb != null) thumbs.put(person.id, thumb);
            }
            runOnUiThread(() -> {
                if (isFinishing()) return;
                people.clear();
                people.addAll(loaded);
                thumbnails.clear();
                thumbnails.putAll(thumbs);
                adapter.notifyDataSetChanged();
                empty.setVisibility(people.isEmpty() ? View.VISIBLE : View.GONE);
                toolbar.setSubtitle(getResources().getQuantityString(
                        R.plurals.people_count, people.size(), people.size()));
                toolbar.getMenu().findItem(R.id.delete_all).setVisible(!people.isEmpty());
            });
        });
    }

    private void confirmDelete(Person person) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.delete_person_title, person.name))
                .setMessage(R.string.delete_person_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.delete, (dialog, which) -> run(() ->
                        FaceDemoApp.from(this).store().delete(person.id)))
                .show();
    }

    private void confirmDeleteAll() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_all_title)
                .setMessage(R.string.delete_all_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.delete_all, (dialog, which) -> run(() ->
                        FaceDemoApp.from(this).store().clear()))
                .show();
    }

    private interface StoreTask {
        void run() throws Exception;
    }

    private void run(StoreTask task) {
        FaceDemoApp.from(this).worker().execute(() -> {
            try {
                task.run();
            } catch (Exception error) {
                runOnUiThread(() -> Toast.makeText(this,
                        getString(R.string.error_processing, error.getMessage()),
                        Toast.LENGTH_LONG).show());
            }
            reload();
        });
    }

    private final class Adapter extends RecyclerView.Adapter<Holder> {
        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_person, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            Person person = people.get(position);
            Bitmap thumb = thumbnails.get(person.id);
            if (thumb != null) {
                holder.photo.setImageBitmap(thumb);
            } else {
                holder.photo.setImageResource(R.drawable.ic_person_placeholder);
            }
            holder.name.setText(person.name);
            holder.details.setText(getString(R.string.person_details,
                    getResources().getQuantityString(R.plurals.photo_count,
                            person.photoCount, person.photoCount),
                    DateFormat.getDateFormat(EnrolledActivity.this).format(new Date(person.enrolledAt))));
            holder.delete.setOnClickListener(view -> confirmDelete(person));
        }

        @Override
        public int getItemCount() {
            return people.size();
        }
    }

    private static final class Holder extends RecyclerView.ViewHolder {
        final ImageView photo;
        final TextView name;
        final TextView details;
        final View delete;

        Holder(View view) {
            super(view);
            photo = view.findViewById(R.id.photo);
            name = view.findViewById(R.id.name);
            details = view.findViewById(R.id.details);
            delete = view.findViewById(R.id.delete);
        }
    }
}
