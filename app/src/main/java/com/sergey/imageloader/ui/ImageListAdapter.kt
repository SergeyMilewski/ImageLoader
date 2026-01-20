package com.sergey.imageloader.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.sergey.imageloader.R
import com.sergey.imageloader.data.ImageItem
import com.sergey.imageloader.databinding.ItemImageBinding
import com.sergey.imageloader.imageloader.ImageLoader

class ImageListAdapter(
    private val imageLoader: ImageLoader
) : ListAdapter<ImageItem, ImageListAdapter.ImageViewHolder>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ImageViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val binding = ItemImageBinding.inflate(inflater, parent, false)
        return ImageViewHolder(binding, imageLoader)
    }

    override fun onBindViewHolder(holder: ImageViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class ImageViewHolder(
        private val binding: ItemImageBinding,
        private val imageLoader: ImageLoader
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: ImageItem) {
            binding.textId.text =
                binding.root.context.getString(R.string.image_id_format, item.id)
            binding.textUrl.text = item.url
            imageLoader.load(item.url, R.drawable.ic_placeholder, binding.imagePreview)
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<ImageItem>() {
            override fun areItemsTheSame(oldItem: ImageItem, newItem: ImageItem): Boolean {
                return oldItem.id == newItem.id
            }

            override fun areContentsTheSame(oldItem: ImageItem, newItem: ImageItem): Boolean {
                return oldItem == newItem
            }
        }
    }
}
