package com.hao.heji.ui.user.login

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.widget.Toolbar
import androidx.fragment.app.Fragment
import org.koin.androidx.viewmodel.ext.android.viewModel as koinViewModel
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.blankj.utilcode.util.LogUtils
import com.blankj.utilcode.util.ToastUtils
import com.lxj.xpopup.XPopup
import com.hao.heji.*
import com.hao.heji.config.Config
import com.hao.heji.databinding.FragmentLoginBinding
import com.hao.heji.ui.MainActivity
import com.hao.heji.ui.base.render
import com.hao.heji.ui.user.register.RegisterUser
import com.lxj.xpopup.impl.InputConfirmPopupView
import kotlinx.coroutines.launch
import java.net.URI

class LoginFragment : Fragment() {
    private val binding: FragmentLoginBinding by lazy { FragmentLoginBinding.inflate(layoutInflater) }
    private val viewModel by koinViewModel<LoginViewModel>()
    private val serverUrlInputConfirm: InputConfirmPopupView by lazy {
        XPopup.Builder(context).asInputConfirm(
            "服务地址", "请输入服务地址，例如 http://192.168.1.10:8080", ""
        ) { input ->
            applyServerUrl(input)
        }
    }
    private val asConfirm by lazy {
        XPopup.Builder(requireActivity()).asConfirm(
            "仅离线使用说明",
            "1.不支持合伙记账   \n" +
                    "2.数据仅存储在本地"
        ) {
            viewModel.enableOfflineMode()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        initView()
        renderView()
        return binding.root
    }

    private fun renderView() {
        render(viewModel) { state ->
            when (state) {
                is LoginUiState.LoginSuccess -> {
                    findNavController().popBackStack()
                    (activity as LoginActivity).startMainActivity()
                    LogUtils.d(state.token)
                }

                is LoginUiState.LoginError -> {
                    ToastUtils.showLong("登陆错误:${state.t.message}")
                }

                is LoginUiState.OfflineRun -> {
                    MainActivity.start(requireActivity())
                    activity?.finish()
                }

                is LoginUiState.ShowServerSetting -> {
                    with(serverUrlInputConfirm) {
                        show()
                        post {
                            editText.setText(state.url)
                        }
                    }
                }
            }
        }
    }

    fun initView() {
        with(binding) {
            tvRegister.setOnClickListener {
                if (!ensureServerUrl()) return@setOnClickListener
                findNavController().navigate(R.id.nav_register)
            }
            btnLogin.setOnClickListener {
                if (!ensureServerUrl()) return@setOnClickListener
                val username = binding.editUser.text.toString()
                val password = binding.editPassword.text.toString()
                viewModel.login(username, password)
            }
            tvNetSetting.setOnClickListener {
                lifecycleScope.launch {
                    viewModel.getServerUrl()
                }
            }
            tvOnlyLocalUse.setOnClickListener {
                asConfirm.show()
            }
        }
    }

    /**
     * 服务地址由用户在本页设置，未设置时不允许登录/注册。
     */
    private fun ensureServerUrl(): Boolean {
        if (Config.serverUrl.isNotBlank()) return true
        ToastUtils.showLong("请先设置服务地址")
        lifecycleScope.launch { viewModel.getServerUrl() }
        return false
    }

    /**
     * 校验并保存用户输入的服务地址，非法输入直接提示并保留弹窗。
     */
    private fun applyServerUrl(raw: String) {
        val url = normalizeServerUrl(raw)
        if (url == null) {
            ToastUtils.showLong("服务地址格式不正确，示例：http://192.168.1.10:8080")
            return
        }
        serverUrlInputConfirm.dismiss()
        lifecycleScope.launch {
            viewModel.saveServerUrl(url)
            updateServerUrlLabel()
            ToastUtils.showShort("服务地址已保存")
        }
    }

    /**
     * 补全 schema、去掉多余空白与末尾斜杠；不合法返回 null。
     */
    private fun normalizeServerUrl(raw: String): String? {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty()) return null
        val withScheme = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "http://$trimmed"
        }
        val uri = runCatching { URI(withScheme) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return null
        if (uri.host.isNullOrBlank()) return null
        return withScheme
    }

    private fun updateServerUrlLabel() {
        val url = Config.serverUrl
        binding.tvNetSetting.text =
            if (url.isBlank()) "未设置服务地址，点击设置" else "服务地址：$url"
    }

    override fun onResume() {
        super.onResume()
        setTitle()
        updateServerUrlLabel()
        autoInputUserInfo()
    }

    private fun autoInputUserInfo() {
        arguments?.let {
            val user: RegisterUser = it.getSerializable("user") as? RegisterUser ?: return
            binding.editUser.setText(user.tel)
            binding.editPassword.setText(user.password)
            ToastUtils.showLong(user.name)
        }
    }

    private fun setTitle() {
        with(activity as LoginActivity) {
            val toolbar = findViewById<Toolbar>(R.id.toolbar)
            toolbar.title = getString(R.string.login)
            toolbar.navigationIcon = null
        }
    }

}