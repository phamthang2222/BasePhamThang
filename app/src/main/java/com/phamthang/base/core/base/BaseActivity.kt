package com.phamthang.base.core.base

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.viewbinding.ViewBinding

abstract class BaseActivity<VM : ViewModel, VB : ViewBinding> : BaseBindingActivity<VB>() {
    lateinit var viewModel: VM

    abstract fun createViewModel(): Class<VM>
    abstract override fun bindViewModel()

    override fun onBeforeInitView() {
        viewModel = ViewModelProvider(this)[createViewModel()]
    }
}
