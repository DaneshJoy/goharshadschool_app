package ir.goharshadedu.school.ui

import android.content.Context
import android.net.Uri
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import ir.goharshadedu.school.R
import ir.goharshadedu.school.auth.AuthOutcome
import ir.goharshadedu.school.auth.SchoolAuthClient

class AuthScreenController(
    root: View,
    private val authClient: SchoolAuthClient,
    private val listener: Listener,
) {
    enum class Mode { LOGIN, REGISTER }

    interface Listener {
        fun onAuthSucceeded()
        fun onOpenExternalUrl(uri: Uri)
    }

    private val context: Context = root.context

    private val container: View = root.findViewById(R.id.authContainer)
    private val heading: TextView = root.findViewById(R.id.authHeading)
    private val tagline: TextView = root.findViewById(R.id.authTagline)
    private val loginTab: TextView = root.findViewById(R.id.loginTab)
    private val registerTab: TextView = root.findViewById(R.id.registerTab)
    private val formTitle: TextView = root.findViewById(R.id.authFormTitle)
    private val formSubtitle: TextView = root.findViewById(R.id.authFormSubtitle)
    private val errorView: TextView = root.findViewById(R.id.authError)
    private val loginForm: View = root.findViewById(R.id.loginForm)
    private val loginIdentifierLayout: TextInputLayout =
        root.findViewById(R.id.loginIdentifierLayout)
    private val loginIdentifier: TextInputEditText = root.findViewById(R.id.loginIdentifier)
    private val loginPasswordLayout: TextInputLayout =
        root.findViewById(R.id.loginPasswordLayout)
    private val loginPassword: TextInputEditText = root.findViewById(R.id.loginPassword)
    private val rememberMe: MaterialCheckBox = root.findViewById(R.id.rememberMe)
    private val loginButton: MaterialButton = root.findViewById(R.id.loginButton)
    private val forgotPassword: TextView = root.findViewById(R.id.forgotPassword)
    private val registerForm: View = root.findViewById(R.id.registerForm)
    private val registerEmailLayout: TextInputLayout =
        root.findViewById(R.id.registerEmailLayout)
    private val registerEmail: TextInputEditText = root.findViewById(R.id.registerEmail)
    private val registerPasswordLayout: TextInputLayout =
        root.findViewById(R.id.registerPasswordLayout)
    private val registerPassword: TextInputEditText = root.findViewById(R.id.registerPassword)
    private val registerButton: MaterialButton = root.findViewById(R.id.registerButton)
    private val privacyNotice: TextView = root.findViewById(R.id.authPrivacy)

    private val regular = AppFonts.regular(context)
    private val medium = AppFonts.medium(context)
    private val bold = AppFonts.bold(context)
    private val extrabold = AppFonts.extrabold(context)

    private var currentMode = Mode.LOGIN
    private var submitting = false
    private var released = false

    val mode: Mode
        get() = currentMode

    init {
        applyTypography()
        setupTabs()
        setupFieldBehavior()
        setupActions()
        selectMode(Mode.LOGIN)
    }

    fun isVisible(): Boolean = container.visibility == View.VISIBLE

    fun show(initialMode: Mode = Mode.LOGIN) {
        if (released) return
        container.animate().cancel()
        container.alpha = 1f
        container.visibility = View.VISIBLE
        submitting = false
        updateEnabledState()
        hideError()
        clearFieldErrors()
        selectMode(initialMode)
    }

    fun hide() {
        if (released) return
        hideKeyboard()
        container.visibility = View.GONE
        submitting = false
        updateEnabledState()
    }

    fun release() {
        released = true
        container.animate().cancel()
        errorView.animate().cancel()
        hideKeyboard()
    }

    private fun applyTypography() {
        heading.typeface = extrabold
        tagline.typeface = regular
        formTitle.typeface = bold
        formSubtitle.typeface = regular
        errorView.typeface = medium
        listOf(
            loginIdentifierLayout,
            loginPasswordLayout,
            registerEmailLayout,
            registerPasswordLayout,
        ).forEach { it.typeface = regular }
        listOf(
            loginIdentifier,
            loginPassword,
            registerEmail,
            registerPassword,
        ).forEach { it.typeface = regular }
        rememberMe.typeface = regular
        loginButton.typeface = bold
        registerButton.typeface = bold
        forgotPassword.typeface = medium
        privacyNotice.typeface = regular
        applyPrivacyNotice()
    }

    private fun applyPrivacyNotice() {
        val linkText = context.getString(R.string.auth_privacy_link)
        val fullText = context.getString(R.string.auth_privacy_notice, linkText)
        val linkStart = fullText.indexOf(linkText)
        if (linkStart < 0) {
            privacyNotice.text = fullText
            return
        }

        val span = SpannableString(fullText)
        span.setSpan(
            object : ClickableSpan() {
                override fun onClick(widget: View) {
                    listener.onOpenExternalUrl(
                        context.getString(R.string.auth_privacy_url).toUri(),
                    )
                }

                override fun updateDrawState(ds: TextPaint) {
                    ds.color = ContextCompat.getColor(context, R.color.brand_primary)
                    ds.typeface = medium
                    ds.isUnderlineText = false
                }
            },
            linkStart,
            linkStart + linkText.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        privacyNotice.text = span
        privacyNotice.movementMethod = LinkMovementMethod.getInstance()
        privacyNotice.highlightColor = ContextCompat.getColor(context, android.R.color.transparent)
    }

    private fun setupTabs() {
        loginTab.setOnClickListener {
            if (!submitting) selectMode(Mode.LOGIN)
        }
        registerTab.setOnClickListener {
            if (!submitting) selectMode(Mode.REGISTER)
        }
    }

    private fun selectMode(mode: Mode) {
        currentMode = mode
        val isLogin = mode == Mode.LOGIN
        loginForm.visibility = if (isLogin) View.VISIBLE else View.GONE
        registerForm.visibility = if (isLogin) View.GONE else View.VISIBLE
        loginTab.isSelected = isLogin
        registerTab.isSelected = !isLogin
        loginTab.typeface = if (isLogin) bold else medium
        registerTab.typeface = if (isLogin) medium else bold
        loginTab.elevation = if (isLogin) dp(2f) else 0f
        registerTab.elevation = if (isLogin) 0f else dp(2f)
        formTitle.setText(if (isLogin) R.string.auth_login_title else R.string.auth_register_title)
        formSubtitle.setText(
            if (isLogin) R.string.auth_login_subtitle else R.string.auth_register_subtitle,
        )
        hideError()
    }

    private fun setupFieldBehavior() {
        bindField(loginIdentifier, loginIdentifierLayout)
        bindField(loginPassword, loginPasswordLayout)
        bindField(registerEmail, registerEmailLayout)
        bindField(registerPassword, registerPasswordLayout)
    }

    private fun bindField(editText: TextInputEditText, layout: TextInputLayout) {
        editText.doAfterTextChanged {
            layout.error = null
            hideError()
        }
    }

    private fun setupActions() {
        loginButton.setOnClickListener { submitLogin() }
        registerButton.setOnClickListener { submitRegister() }
        forgotPassword.setOnClickListener {
            listener.onOpenExternalUrl(
                context.getString(R.string.auth_forgot_password_url).toUri(),
            )
        }
        loginPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitLogin()
                true
            } else {
                false
            }
        }
        registerPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitRegister()
                true
            } else {
                false
            }
        }
    }

    private fun submitLogin() {
        if (submitting) return
        val identifier = loginIdentifier.text?.toString().orEmpty().trim()
        val password = loginPassword.text?.toString().orEmpty()
        var valid = true
        if (identifier.isEmpty()) {
            loginIdentifierLayout.error = context.getString(R.string.auth_error_identifier_required)
            valid = false
        }
        if (password.isEmpty()) {
            loginPasswordLayout.error = context.getString(R.string.auth_error_password_required)
            valid = false
        }
        if (!valid) return

        hideError()
        hideKeyboard()
        setSubmitting(true)
        authClient.login(identifier, password, rememberMe.isChecked) { outcome ->
            handleOutcome(outcome)
        }
    }

    private fun submitRegister() {
        if (submitting) return
        val email = registerEmail.text?.toString().orEmpty().trim()
        val password = registerPassword.text?.toString().orEmpty()
        var valid = true
        if (email.isEmpty()) {
            registerEmailLayout.error = context.getString(R.string.auth_error_email_required)
            valid = false
        } else if (!isValidEmail(email)) {
            registerEmailLayout.error = context.getString(R.string.auth_error_email_invalid)
            valid = false
        }
        if (password.isEmpty()) {
            registerPasswordLayout.error = context.getString(R.string.auth_error_password_required)
            valid = false
        }
        if (!valid) return

        hideError()
        hideKeyboard()
        setSubmitting(true)
        authClient.register(email, password) { outcome ->
            handleOutcome(outcome)
        }
    }

    private fun handleOutcome(outcome: AuthOutcome) {
        if (released || !isVisible()) return
        setSubmitting(false)
        when (outcome) {
            is AuthOutcome.Success -> {
                hideKeyboard()
                listener.onAuthSucceeded()
            }
            is AuthOutcome.Failure -> {
                val message = outcome.message?.takeIf { it.isNotBlank() }
                    ?: context.getString(R.string.auth_error_network)
                showError(message)
            }
        }
    }

    private fun setSubmitting(value: Boolean) {
        submitting = value
        updateEnabledState()
    }

    private fun updateEnabledState() {
        val enabled = !submitting
        loginTab.isEnabled = enabled
        registerTab.isEnabled = enabled
        loginTab.alpha = if (enabled) 1f else 0.6f
        registerTab.alpha = if (enabled) 1f else 0.6f
        listOf(
            loginIdentifier,
            loginPassword,
            rememberMe,
            loginButton,
            registerEmail,
            registerPassword,
            registerButton,
        ).forEach { it.isEnabled = enabled }
        val loginLoading = submitting && currentMode == Mode.LOGIN
        val registerLoading = submitting && currentMode == Mode.REGISTER
        loginButton.text = context.getString(
            if (loginLoading) R.string.auth_login_loading else R.string.auth_login_button,
        )
        registerButton.text = context.getString(
            if (registerLoading) R.string.auth_register_loading else R.string.auth_register_button,
        )
    }

    private fun showError(message: String) {
        errorView.animate().cancel()
        errorView.text = message
        errorView.visibility = View.VISIBLE
        errorView.alpha = 0f
        errorView.animate().alpha(1f).setDuration(200L).start()
    }

    private fun hideError() {
        errorView.animate().cancel()
        errorView.alpha = 1f
        errorView.visibility = View.GONE
    }

    private fun clearFieldErrors() {
        loginIdentifierLayout.error = null
        loginPasswordLayout.error = null
        registerEmailLayout.error = null
        registerPasswordLayout.error = null
    }

    private fun hideKeyboard() {
        val view = container.findFocus()
            ?: loginIdentifier.takeIf { it.hasFocus() }
            ?: registerEmail.takeIf { it.hasFocus() }
        val inputMethodManager =
            context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        if (view != null) {
            inputMethodManager?.hideSoftInputFromWindow(view.windowToken, 0)
            view.clearFocus()
        }
    }

    private fun isValidEmail(value: String): Boolean =
        EMAIL_PATTERN.matches(value)

    private fun dp(value: Float): Float = value * context.resources.displayMetrics.density

    private companion object {
        val EMAIL_PATTERN = Regex("""^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$""")
    }
}
