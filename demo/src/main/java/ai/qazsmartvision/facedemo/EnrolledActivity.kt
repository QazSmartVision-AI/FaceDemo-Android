package ai.qazsmartvision.facedemo

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.text.format.DateFormat
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.Date

/** Grid of enrolled people with their face thumbnails. */
class EnrolledActivity : AppCompatActivity() {
    private val people = mutableListOf<Person>()
    private val thumbnails = HashMap<String, Bitmap>()
    private val adapter = Adapter()
    private lateinit var empty: View
    private lateinit var toolbar: MaterialToolbar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_enrolled)
        toolbar = findViewById(R.id.toolbar)
        toolbar.setNavigationOnClickListener { finish() }
        toolbar.setOnMenuItemClickListener { item ->
            if (item.itemId == R.id.delete_all) {
                confirmDeleteAll()
                true
            } else {
                false
            }
        }
        empty = findViewById(R.id.empty)
        val grid = findViewById<RecyclerView>(R.id.grid)
        grid.layoutManager = GridLayoutManager(this, 2)
        grid.adapter = adapter
        reload()
    }

    @SuppressLint("NotifyDataSetChanged")
    private fun reload() {
        val app = FaceDemoApp.from(this)
        app.worker.execute {
            val loaded = app.store().people()
            val thumbs = HashMap<String, Bitmap>()
            for (person in loaded) {
                BitmapFactory.decodeFile(person.thumbnail.path)?.let { thumbs[person.id] = it }
            }
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                people.clear()
                people.addAll(loaded)
                thumbnails.clear()
                thumbnails.putAll(thumbs)
                adapter.notifyDataSetChanged()
                empty.visibility = if (people.isEmpty()) View.VISIBLE else View.GONE
                toolbar.subtitle = resources.getQuantityString(R.plurals.people_count, people.size, people.size)
                toolbar.menu.findItem(R.id.delete_all).isVisible = people.isNotEmpty()
            }
        }
    }

    private fun confirmDelete(person: Person) {
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.delete_person_title, person.name))
            .setMessage(R.string.delete_person_message)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                runOnStore { FaceDemoApp.from(this).store().delete(person.id) }
            }
            .show()
    }

    private fun confirmDeleteAll() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_all_title)
            .setMessage(R.string.delete_all_message)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.delete_all) { _, _ ->
                runOnStore { FaceDemoApp.from(this).store().clear() }
            }
            .show()
    }

    /** Runs a store change on the worker, reports a failure, then reloads the grid. */
    private fun runOnStore(task: () -> Unit) {
        FaceDemoApp.from(this).worker.execute {
            try {
                task()
            } catch (error: Exception) {
                runOnUiThread {
                    Toast.makeText(this, getString(R.string.error_processing, error.message),
                        Toast.LENGTH_LONG).show()
                }
            }
            reload()
        }
    }

    private inner class Adapter : RecyclerView.Adapter<Holder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(LayoutInflater.from(parent.context).inflate(R.layout.item_person, parent, false))

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val person = people[position]
            val thumb = thumbnails[person.id]
            if (thumb != null) {
                holder.photo.setImageBitmap(thumb)
            } else {
                holder.photo.setImageResource(R.drawable.ic_person_placeholder)
            }
            holder.name.text = person.name
            holder.details.text = getString(R.string.person_details,
                resources.getQuantityString(R.plurals.photo_count, person.photoCount, person.photoCount),
                DateFormat.getDateFormat(this@EnrolledActivity).format(Date(person.enrolledAt)))
            holder.delete.setOnClickListener { confirmDelete(person) }
        }

        override fun getItemCount() = people.size
    }

    private class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val photo: ImageView = view.findViewById(R.id.photo)
        val name: TextView = view.findViewById(R.id.name)
        val details: TextView = view.findViewById(R.id.details)
        val delete: View = view.findViewById(R.id.delete)
    }
}
