package com.phamthang.base.core.base

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.viewbinding.ViewBinding

abstract class BaseFragment<VM : ViewModel, VB : ViewBinding> : BaseBindingFragment<VB>() {
    lateinit var viewModel: VM

    abstract fun createViewModel(): Class<VM>
    abstract override fun bindViewModel()

    override fun onAttach(context: Context) {
        super.onAttach(context)
        TAG = javaClass.simpleName
        viewModel = ViewModelProvider(this)[createViewModel()]
    }
}
