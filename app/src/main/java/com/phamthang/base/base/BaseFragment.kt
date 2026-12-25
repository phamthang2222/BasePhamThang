package com.phamthang.base.base

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.viewbinding.ViewBinding
import com.phamthang.base.platform.locale.LocaleHelper

abstract class BaseFragment<VB : ViewBinding> : Fragment() {
    var TAG = "BaseFragment"

    private var _binding: VB? = null
    protected val binding: VB
        get() = _binding ?: error("Binding is only valid between onCreateView and onDestroyView")

    val isBindingInitialized get() = _binding != null

    override fun onCreate(savedInstanceState: Bundle?) {
        LocaleHelper.setLocale(requireContext())
        super.onCreate(savedInstanceState)
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        TAG = javaClass.simpleName
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = getViewDataBinding(inflater, container)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initView()
        bindViewModel()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    abstract fun getViewDataBinding(inflater: LayoutInflater, container: ViewGroup?): VB
    abstract fun initView()
    open fun bindViewModel() = Unit

    fun showActivity(act: Class<*>, bundle: Bundle?) {
        val intent = Intent(requireContext(), act)
        intent.putExtras(bundle ?: Bundle())
        startActivity(intent)
    }
}
