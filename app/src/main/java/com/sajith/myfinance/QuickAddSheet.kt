package com.sajith.myfinance

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.ViewModelProvider
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.sajith.myfinance.ui.QuickAddViewModel
import com.sajith.myfinance.ui.collectWhileStarted
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.take

/** The fastest way to add an expense: type an amount, then tap a category to save it. */
class QuickAddSheet : BottomSheetDialogFragment() {

    private val viewModel by lazy {
        ViewModelProvider(requireActivity(), QuickAddViewModel.Factory)[QuickAddViewModel::class.java]
    }

    // The sheet takes a moment to close; this stops a second tap saving the expense twice
    private var isClosing = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.sheet_quick_add, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val amountLayout = view.findViewById<TextInputLayout>(R.id.textInputLayoutQuickAmount)
        val amountInput = view.findViewById<TextInputEditText>(R.id.editTextQuickAmount)

        amountInput.doAfterTextChanged { amountLayout.error = null }
        amountInput.requestFocus()

        view.findViewById<Button>(R.id.buttonMoreDetails).setOnClickListener {
            if (isClosing) return@setOnClickListener
            isClosing = true
            startActivity(
                Intent(requireContext(), AddTransactionActivity::class.java)
                    .putExtra(AddTransactionActivity.EXTRA_AMOUNT, amountInput.text.toString())
            )
            dismiss()
        }

        // Only the first list: the buttons must not move around while the sheet is open
        viewLifecycleOwner.collectWhileStarted(viewModel.categories.filterNotNull().take(1)) { categories ->
            showCategories(view.findViewById(R.id.chipGroupCategories), categories) { category ->
                if (isClosing) return@showCategories
                if (viewModel.save(amountInput.text.toString(), category)) {
                    isClosing = true
                    dismiss()
                } else {
                    amountLayout.error = getString(R.string.quick_add_invalid_amount)
                    amountInput.requestFocus()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val sheetDialog = dialog as? BottomSheetDialog ?: return
        sheetDialog.behavior.skipCollapsed = true
        sheetDialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        @Suppress("DEPRECATION") // Its replacement needs Android 11+; this works on every version
        sheetDialog.window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE or
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        )
    }

    private fun showCategories(group: ChipGroup, categories: List<String>, onClick: (String) -> Unit) {
        group.removeAllViews()
        categories.forEach { category ->
            val chip = layoutInflater.inflate(R.layout.item_quick_category, group, false) as Chip
            chip.text = category
            chip.setOnClickListener { onClick(category) }
            group.addView(chip)
        }
    }

    companion object {
        const val TAG = "QuickAddSheet"
    }
}
