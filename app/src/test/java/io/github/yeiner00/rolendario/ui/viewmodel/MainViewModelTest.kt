package io.github.yeiner00.rolendario.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainViewModelTest {

    private fun createViewModel(): MainViewModel {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return MainViewModel(context.applicationContext as Application, savedStateHandle = androidx.lifecycle.SavedStateHandle())
    }

    @Test
    fun `goToToday sets current month and selected date to today`() {
        val viewModel = createViewModel()
        val pastMonth = YearMonth.now().minusMonths(3)
        viewModel.selectMonth(pastMonth)
        viewModel.selectDate(pastMonth.atDay(5))

        viewModel.goToToday()

        assertEquals(YearMonth.now(), viewModel.currentMonth.value)
        assertEquals(LocalDate.now(), viewModel.selectedDate.value)
    }
}
