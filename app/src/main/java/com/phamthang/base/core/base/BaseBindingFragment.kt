package com.phamthang.base.core.base

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.viewbinding.ViewBinding
import com.phamthang.base.core.util.SystemUtil

abstract class BaseBindingFragment<VB : ViewBinding> : Fragment() {
    var TAG: String = javaClass.simpleName

    private var _binding: VB? = null
    protected val binding: VB get() = requireBinding()

    protected fun requireBinding(): VB =
        checkNotNull(_binding) { "Binding is only valid between onCreateView and onDestroyView." }

    val isBindingInitialized: Boolean get() = _binding != null

    protected var baseActivity: BaseBindingActivity<*>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        SystemUtil.setLocale(requireContext())
        baseActivity = activity as? BaseBindingActivity<*>
        super.onCreate(savedInstanceState)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val inflated = inflateBinding(inflater, container)
        _binding = inflated
        return inflated.root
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

    abstract fun inflateBinding(inflater: LayoutInflater, container: ViewGroup?): VB
    abstract fun initView()
    protected open fun bindViewModel() = Unit

    fun showActivity(act: Class<*>, bundle: Bundle?) {
        val intent = Intent(requireActivity(), act)
        intent.putExtras(bundle ?: Bundle())
        startActivity(intent)
    }

    inline fun <reified VM : ViewModel> Fragment.activityViewModel(): VM {
        return ViewModelProvider(requireActivity())[VM::class.java]
    }
}
