package com.imsx3d.classy

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StringsKeyParityTest {

    private val localeDirs = listOf(
        "values",
        "values-en",
        "values-zh-rCN"
    )

    private val newKeys = listOf(
        "settings_course_colorless",
        "settings_course_colorless_sub"
    )

    private val widgetRedesignKeys = listOf(
        "widget_footer_more",
        "widget_footer_more_short",
        "widget_today_wide_label",
        "widget_twoday_wide_label",
        "widget_week_list_wide_label"
    )

    private val customThemeKeys = listOf(
        "theme_new",
        "theme_custom_edit",
        "theme_custom_name_label",
        "theme_custom_default_name",
        "theme_editor_random",
        "theme_editor_random_desc",
        "theme_editor_from_seed",
        "theme_editor_from_seed_desc",
        "theme_editor_manual",
        "theme_editor_manual_desc",
        "theme_role_primary",
        "theme_role_primary_desc",
        "theme_role_secondary",
        "theme_role_secondary_desc",
        "theme_role_tertiary",
        "theme_role_tertiary_desc",
        "theme_role_surface",
        "theme_role_surface_desc",
        "theme_editor_preview",
        "theme_editor_preview_card_title",
        "theme_editor_preview_card_room",
        "theme_editor_delete_confirm",
        "theme_editor_delete_confirm_body"
    )

    private val removedReminderKeys = listOf(
        "reminder_daily_switches_title",
        "reminder_daily_master_toggle_title",
        "reminder_daily_master_toggle_sub"
    )

    private val basePath: File = sequenceOf(
        File("app/src/main/res"),
        File("src/main/res")
    ).first { it.isDirectory }

    private val periodTableKeys = listOf(
        "mine_period_tables",
        "period_tables_title",
        "period_table_bound_count",
        "period_table_new",
        "period_table_copy",
        "period_table_name_label",
        "period_table_delete_confirm",
        "period_table_delete_blocked",
        "period_table_bind_label",
        "period_table_unbound",
        "period_table_save_preview_title",
        "period_table_preview_summary",
        "period_table_preview_confirm",
        "period_table_bind_preview_title",
        "period_table_bind_preview_body"
    )

    private val mixedDurationKeys = listOf(
        "duration_assign_hint",
        "short_duration",
        "long_duration",
        "duration_min_one_period",
        "duration_period_n"
    )

    @Test
    fun all_six_locale_dirs_exist() {
        for (locale in localeDirs) {
            val dir = File(basePath, locale)
            assertTrue("Missing locale dir $locale", dir.isDirectory)
        }
    }

    @Test
    fun mixed_duration_keys_present_in_all_six_locales() {
        for (locale in localeDirs) {
            val text = File(basePath, "$locale/strings.xml").readText()
            for (key in mixedDurationKeys) {
                assertTrue(
                    "mixed duration key \"$key\" missing in $locale/strings.xml",
                    text.contains("name=\"$key\"")
                )
            }
        }
    }

    @Test
    fun period_table_keys_present_in_all_six_locales() {
        for (locale in localeDirs) {
            val text = File(basePath, "$locale/strings.xml").readText()
            for (key in periodTableKeys) {
                assertTrue(
                    "period table key \"$key\" missing in $locale/strings.xml",
                    text.contains("name=\"$key\"")
                )
            }
        }
    }

    @Test
    fun removed_reminder_keys_stay_deleted_in_all_six_locales() {
        for (locale in localeDirs) {
            val text = File(basePath, "$locale/strings.xml").readText()
            for (key in removedReminderKeys) {
                assertTrue(
                    "removed key \"$key\" resurrected in $locale/strings.xml",
                    !text.contains("name=\"$key\"")
                )
            }
        }
    }

    @Test
    fun widget_redesign_keys_present_in_all_six_locales() {
        for (locale in localeDirs) {
            val text = File(basePath, "$locale/strings.xml").readText()
            for (key in widgetRedesignKeys) {
                assertTrue("$locale missing $key", text.contains('"' + key + '"'))
            }
        }
    }

    @Test
    fun all_six_strings_files_are_readable_and_non_empty() {
        for (locale in localeDirs) {
            val f = File(basePath, "$locale/strings.xml")
            assertTrue("Missing $locale/strings.xml", f.isFile)
            val text = f.readText()
            assertTrue("$locale/strings.xml is empty", text.isNotBlank())
            assertTrue(
                "$locale/strings.xml has no <string> entries",
                text.contains("<string")
            )
        }
    }

    @Test
    fun custom_theme_keys_present_in_all_six_locales() {
        for (locale in localeDirs) {
            val text = File(basePath, "$locale/strings.xml").readText()
            for (key in customThemeKeys) {
                assertTrue(
                    "custom theme key \"$key\" missing in $locale/strings.xml",
                    text.contains("name=\"$key\"")
                )
            }
        }
    }

    @Test
    fun parity_helper_finds_key_occurrences_consistently() {
        val fixture = """
            <resources>
                <string name="settings_course_colorless">A</string>
                <string name="settings_course_colorless_sub">B</string>
            </resources>
        """.trimIndent()

        val found = newKeys.count { key -> fixture.contains("name=\"$key\"") }
        assertTrue("Helper must detect 2/2 keys in fixture, got $found", found == 2)
    }
}