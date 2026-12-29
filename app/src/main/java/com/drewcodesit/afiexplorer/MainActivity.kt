/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer

import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.content.res.ResourcesCompat
import androidx.core.os.bundleOf
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.navOptions
import androidx.preference.PreferenceManager
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.drewcodesit.afiexplorer.databinding.ActivityMainBinding
import com.drewcodesit.afiexplorer.ui.search.SearchBottomSheet
import com.drewcodesit.afiexplorer.util.worker.UpdateWorker
import es.dmoral.toasty.Toasty
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var sharedPreferences: SharedPreferences
    private lateinit var navController: NavController

    private val destinationListener =
        NavController.OnDestinationChangedListener { _, destination, _ ->

            updateToolbarSelection(destination)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        sharedPreferences =
            PreferenceManager.getDefaultSharedPreferences(this)

        // Draw behind system bars.
        WindowCompat.setDecorFitsSystemWindows(window, false)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupWindowInsets()
        setupWorkManager()
        setupNavigation()
        setupFloatingToolbar()
        setupSearch()
        toastyConfig()
    }

    // NAVIGATION
    private fun setupNavigation() {

        val navHostFragment = supportFragmentManager
            .findFragmentById(
                R.id.nav_host_fragment_activity_main
            ) as NavHostFragment

        navController = navHostFragment.navController
        navController.addOnDestinationChangedListener(
            destinationListener
        )
    }

    // FLOATING TOOLBAR
    private fun setupFloatingToolbar() {
        binding.floatingToolbarButtonBold.setOnClickListener { navigateTo(R.id.navigation_browse) }
        binding.floatingToolbarButtonItalic.setOnClickListener { navigateTo(R.id.navigation_library) }
        binding.floatingToolbarButtonUnderlined.setOnClickListener { navigateTo(R.id.navigation_options_menu) }
    }

    private fun navigateTo(destinationId: Int) {
        if (navController.currentDestination?.id == destinationId) {
            return
        }

        navController.navigate(
            resId = destinationId,
            args = null,
            navOptions = navOptions {
                launchSingleTop = true

                // Each tab becomes the only entry on the stack, so back exits the app
                // from any tab. saveState/restoreState keep each tab's state
                // (filters, scroll position) when you come back to it.
                popUpTo(navController.graph.findStartDestination().id) {
                    //inclusive = true
                    saveState = true
                }
                restoreState = true
            }
        )
    }

    private fun updateToolbarSelection(
        destination: NavDestination
    ) {

        val selectedDestination = destination.hierarchy
            .firstOrNull { current ->
                current.id == R.id.navigation_browse ||
                        current.id == R.id.navigation_library ||
                        current.id == R.id.navigation_options_menu
            }?.id

        binding.floatingToolbarButtonBold.isChecked = selectedDestination == R.id.navigation_browse
        binding.floatingToolbarButtonItalic.isChecked = selectedDestination == R.id.navigation_library
        binding.floatingToolbarButtonUnderlined.isChecked = selectedDestination == R.id.navigation_options_menu
    }

    // WORKMANAGER
    private fun setupWorkManager() {

        val workRequest = PeriodicWorkRequestBuilder<UpdateWorker>(
            15,
            TimeUnit.MINUTES
        ).build()

        WorkManager.getInstance(applicationContext)
            .enqueueUniquePeriodicWork(
                "pub_update_check",
                ExistingPeriodicWorkPolicy.KEEP,
                workRequest
            )
    }

    // WINDOW INSETS
    private fun setupWindowInsets() {

        val navHost = binding.navHostFragmentActivityMain
        val floatingToolbar = binding.floatingToolbar

        val toolbarBaseMargin =
            (floatingToolbar.layoutParams as CoordinatorLayout.LayoutParams)
                .bottomMargin

        ViewCompat.setOnApplyWindowInsetsListener(navHost) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(top = systemBars.top)
            insets
        }

        ViewCompat.setOnApplyWindowInsetsListener(floatingToolbar) { view, insets ->

            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())

            view.updateLayoutParams<CoordinatorLayout.LayoutParams> {
                bottomMargin = toolbarBaseMargin + systemBars.bottom
            }
            insets
        }

        ViewCompat.requestApplyInsets(binding.root)
    }

    // NAVIGATION UP
    override fun onSupportNavigateUp(): Boolean {
        return navController.navigateUp() || super.onSupportNavigateUp()
    }

    // LIFECYCLE CLEANUP
    override fun onDestroy() {

        if (::navController.isInitialized) {
            navController.removeOnDestinationChangedListener(
                destinationListener
            )
        }

        super.onDestroy()
    }

    // TOASTY CONFIGURATION
    private fun toastyConfig() {

        val typeface = ResourcesCompat.getFont(
            applicationContext,
            R.font.roboto
        )

        Toasty.Config.getInstance()
            .setTextSize(14)
            .setToastTypeface(typeface!!)
            .supportDarkTheme(true)
            .apply()
    }

    // SEARCH
    private fun setupSearch() {
        binding.fabSearch.setOnClickListener {
            if (supportFragmentManager.findFragmentByTag(SearchBottomSheet.TAG) == null) {
                SearchBottomSheet.newInstance()
                    .show(supportFragmentManager, SearchBottomSheet.TAG)
            }
        }

        // When the sheet returns a query: make sure Browse is showing,
        // then hand the query to it. The result is held until Browse listens.
        supportFragmentManager.setFragmentResultListener(
            SearchBottomSheet.REQUEST_KEY,
            this
        ) { _, bundle ->
            val query = bundle.getString(SearchBottomSheet.RESULT_QUERY).orEmpty()

            navigateTo(R.id.navigation_browse)

            supportFragmentManager.setFragmentResult(
                BROWSE_QUERY_REQUEST_KEY,
                bundleOf(BROWSE_QUERY_RESULT to query)
            )
        }
    }

    companion object {
        const val BROWSE_QUERY_REQUEST_KEY = "browse_query_request"
        const val BROWSE_QUERY_RESULT = "query"
    }
}