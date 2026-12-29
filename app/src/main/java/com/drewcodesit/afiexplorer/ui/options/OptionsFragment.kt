/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.ui.options

import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.fragment.app.Fragment
import androidx.preference.PreferenceManager
import com.drewcodesit.afiexplorer.R
import com.drewcodesit.afiexplorer.databinding.FragmentOptionsBinding
import com.drewcodesit.afiexplorer.ui.sheet.BottomSheetUserActions
import com.drewcodesit.afiexplorer.ui.sheet.SheetAction
import com.drewcodesit.afiexplorer.ui.sheet.SheetMenu
import com.drewcodesit.afiexplorer.util.Config
import com.drewcodesit.afiexplorer.util.Config.getDBVersion
import com.google.android.gms.oss.licenses.v2.OssLicensesMenuActivity
import com.google.android.material.snackbar.Snackbar

class OptionsFragment : Fragment() {
    private var _binding : FragmentOptionsBinding? = null
    private val binding get() = _binding!!
    private lateinit var sharedPreferences: SharedPreferences

    private val deviceInfoText =
        "Manufacturer: ${Build.MANUFACTURER}\n" +
                "Model: ${Build.MODEL}\n" +
                "SDK: ${Build.VERSION.SDK_INT}\n" +
                "Board: ${Build.BOARD}\n" +
                "OS: Android ${Build.VERSION.RELEASE}\n" +
                "Arch: ${Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"}\n" +
                "Product: ${Build.PRODUCT}"

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOptionsBinding.inflate(inflater, container, false)

        sharedPreferences = PreferenceManager.getDefaultSharedPreferences(requireContext())

        binding.optionsRecycler.adapter = OptionsAdapter(buildOptionItems())
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupSheetResultListener()
    }

    private fun buildOptionItems(): List<OptionsItems>{
        val versionHeader = resources.getString(R.string.version_header)
        val databaseVersion = resources.getString(R.string.database_version, requireContext().getDBVersion())

        val versionName = requireActivity().packageManager.getPackageInfo(requireActivity().packageName, 0).versionName
        val formattedVersionText = resources.getString(R.string.version_text, versionHeader, versionName)

        return listOf(
            OptionsItems.Section("About"),
            OptionsItems.Row(
                title = formattedVersionText,
                subtitle = databaseVersion,
                iconRes = R.drawable.ic_database
            ) { showDeviceInfo() },

            OptionsItems.Section("Appearance"),
            OptionsItems.Row(
                title = getString(R.string.change_theme),
                subtitle = currentThemeLabel(),
                iconRes = R.drawable.follow_system
            ) { changeTheme() },

            OptionsItems.Section("Support the app"),
            OptionsItems.Row(
                title = getString(R.string.app_sponsorship),
                iconRes = R.drawable.ic_coffee
            ) { getLink(resources.getString(R.string.app_sponsorship_url)) },
            OptionsItems.Row(
                title = getString(R.string.rating_header),
                iconRes = R.drawable.ic_thumbs_up
            ) { getLink(resources.getString(R.string.playstore_link)) },

            OptionsItems.Section("Get in touch"),
            OptionsItems.Row(
                title = getString(R.string.feedback_header),
                iconRes = R.drawable.ic_feedback
            ) { feedBack() },
            OptionsItems.Row(
                title = getString(R.string.social_header),
                iconRes = R.drawable.ic_linkedin
            ) { socialMediaConnections() },

            OptionsItems.Section("Resources"),
            OptionsItems.Row(
                title = getString(R.string.resilience_summary),
                iconRes = R.drawable.ic_digital_wellbeing
            ) { getLink(resources.getString(R.string.resilience_url)) },
            OptionsItems.Row(
                title = getString(R.string.doctrine_summary),
                iconRes = R.drawable.ic_network_intelligence
            ) { getLink(resources.getString(R.string.af_doctrine_url)) },
            OptionsItems.Row(
                title = getString(R.string.epubs_notice),
                iconRes = R.drawable.ic_change_log
            ) { getLink(resources.getString(R.string.epubs_notice_url)) },

            OptionsItems.Section("Legal"),
            OptionsItems.Row(
                title = getString(R.string.privacy_policy),
                iconRes = R.drawable.ic_error
            ) { getLink(resources.getString(R.string.privacy_url)) },
            OptionsItems.Row(
                title = getString(R.string.licenses),
                iconRes = R.drawable.ic_publications
            ) { showOpenSource() },
        )
    }

    private fun refreshOptions() {
        binding.optionsRecycler.adapter = OptionsAdapter(buildOptionItems())
    }

    private fun getLink(link: String){
        val intent = Intent(Intent.ACTION_VIEW)
        intent.data = (link.toUri())
        startActivity(intent)
    }

    private fun feedBack(){
        val versionHeader = resources.getString(R.string.version_header)
        val versionName = requireActivity().packageManager.getPackageInfo(requireActivity().packageName, 0).versionName
        val formattedVersionText = resources.getString(R.string.version_text, versionHeader, versionName)

        val send = Intent(Intent.ACTION_SENDTO)

        // Email subject (App Name and Version Code for troubleshooting)
        val uriText = "mailto:" +
                Uri.encode("drewstephensdesigns@gmail.com") +
                "?subject=" + Uri.encode("App Feedback: ") +
                resources.getString(R.string.app_name) + " " + formattedVersionText
        val uri = uriText.toUri()
        send.data = uri

        // Displays apps that are able to handle email
        startActivity(Intent.createChooser(send, "Send feedback..."))
    }


    private fun showOpenSource(){
        startActivity(Intent(requireContext(), OssLicensesMenuActivity::class.java))
    }

    // Long Press to Copy href links to clipboard
    private fun onLongClick(href: String) {
        // copy the link to the clipboard
        Config.save(requireContext(), href)
        // show the snackBar with open action
        Snackbar.make(
            binding.root,
            R.string.copied_to_clipboard,
            Snackbar.LENGTH_LONG
        )
            .setAction(R.string.open_copied) {
                val intent = Intent(Intent.ACTION_VIEW)
                intent.data = (href.toUri())
                startActivity(intent)
            }
            .setAnimationMode(Snackbar.ANIMATION_MODE_FADE)
            .show()
    }

    // THEME
    private fun savedThemeMode(): Int = sharedPreferences.getInt(
        getString(R.string.pref_key_mode_night),
        AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
    )

    private fun currentThemeLabel(): String = when (savedThemeMode()) {
        AppCompatDelegate.MODE_NIGHT_NO -> getString(R.string.theme_light)
        AppCompatDelegate.MODE_NIGHT_YES -> getString(R.string.theme_dark)
        else -> getString(R.string.theme_system)
    }

    private fun themeModeFor(action: SheetAction): Int = when (action) {
        SheetAction.THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
        SheetAction.THEME_DARK -> AppCompatDelegate.MODE_NIGHT_YES
        else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
    }

    private fun changeTheme() {
        // The active theme is greyed out so the sheet shows what's selected now.
        val current = when (savedThemeMode()) {
            AppCompatDelegate.MODE_NIGHT_NO -> SheetAction.THEME_LIGHT
            AppCompatDelegate.MODE_NIGHT_YES -> SheetAction.THEME_DARK
            else -> SheetAction.THEME_SYSTEM
        }

        BottomSheetUserActions.show(
            fragmentManager = childFragmentManager,
            menu = SheetMenu.THEME,
            title = getString(R.string.change_theme),
            disabled = setOf(current)
        )
    }

    private fun applyTheme(mode: Int) {
        // Save first: changing the mode can recreate the activity right away.
        sharedPreferences.edit {
            putInt(getString(R.string.pref_key_mode_night), mode)
        }
        AppCompatDelegate.setDefaultNightMode(mode)

        // The activity only recreates if the effective theme changed
        // (Light to Follow system on a light phone doesn't), so refresh the subtitle.
        if (_binding != null) refreshOptions()
    }

    private fun socialMediaConnections(){
        BottomSheetUserActions.show(
            fragmentManager = childFragmentManager,
            menu = SheetMenu.SOCIAL,
            title = "Let's Connect!"
        )
    }

    // Registered every time the view is created, so it survives rotation.
    private fun setupSheetResultListener() {
        childFragmentManager.setFragmentResultListener(
            BottomSheetUserActions.REQUEST_KEY,
            viewLifecycleOwner
        ) { _, bundle ->
            val result = BottomSheetUserActions.parseResult(bundle)
                ?: return@setFragmentResultListener

            when (result.action) {
                SheetAction.OPEN_LINKEDIN -> getLink(resources.getString(R.string.developer_linkedin_url))
                SheetAction.OPEN_GITHUB -> getLink(resources.getString(R.string.developer_github_url))
                SheetAction.OPEN_INSTAGRAM -> getLink(resources.getString(R.string.developer_instagram_url))
                SheetAction.OPEN_REDDIT -> getLink(resources.getString(R.string.developer_reddit_url))
                SheetAction.OPEN_CHANGE_LOG -> getLink(resources.getString(R.string.change_log_url))

                SheetAction.THEME_LIGHT,
                SheetAction.THEME_DARK,
                SheetAction.THEME_SYSTEM -> applyTheme(themeModeFor(result.action))

                SheetAction.COPY_DEVICE_INFO -> Config.save(requireContext(), deviceInfoText)
                else -> Unit
            }
        }
    }

    // Displays users device info
    private fun showDeviceInfo(){
        BottomSheetUserActions.show(
            fragmentManager = childFragmentManager,
            menu = SheetMenu.DEVICE_INFO,
            title = getString(R.string.device_info_title),
            detail = deviceInfoText
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}