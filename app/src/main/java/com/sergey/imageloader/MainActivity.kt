package com.sergey.imageloader

import android.os.Bundle
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.sergey.imageloader.databinding.ActivityMainBinding
import com.sergey.imageloader.imageloader.ImageLoader
import com.sergey.imageloader.ui.ImageListAdapter
import com.sergey.imageloader.ui.ImageListViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var imageLoader: ImageLoader
    private lateinit var adapter: ImageListAdapter
    private val viewModel: ImageListViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)

        imageLoader = ImageLoader.with(applicationContext)
        adapter = ImageListAdapter(imageLoader)
        binding.contentMain.recyclerImages.layoutManager = LinearLayoutManager(this)
        binding.contentMain.recyclerImages.adapter = adapter

        binding.contentMain.buttonInvalidateCache.setOnClickListener {
            imageLoader.invalidateCache()
            adapter.notifyDataSetChanged()
            Toast.makeText(this, R.string.cache_cleared, Toast.LENGTH_SHORT).show()
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.items.collect { items ->
                        adapter.submitList(items)
                    }
                }
                launch {
                    viewModel.loading.collect { isLoading ->
                        binding.contentMain.progressLoading.isVisible = isLoading
                    }
                }
                launch {
                    viewModel.error.collect { message ->
                        val showError = !message.isNullOrBlank()
                        binding.contentMain.textError.isVisible = showError
                        binding.contentMain.textError.text = message.orEmpty()
                    }
                }
            }
        }
    }
}
