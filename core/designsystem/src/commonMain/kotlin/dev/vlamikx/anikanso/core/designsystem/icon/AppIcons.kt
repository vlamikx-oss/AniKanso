// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.icon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import dev.vlamikx.anikanso.core.designsystem.generated.resources.Res
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_add
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_add_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_arrow_back
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_arrow_back_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_arrow_drop_down
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_arrow_drop_down_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_arrow_forward
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_arrow_forward_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_bookmark
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_bookmark_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_calendar_today
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_calendar_today_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_check
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_check_circle
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_check_circle_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_check_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_checklist
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_checklist_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_chevron_left
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_chevron_left_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_chevron_right
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_chevron_right_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_close
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_close_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_cloud_off
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_cloud_off_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_cloud_upload
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_cloud_upload_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_collections_bookmark
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_collections_bookmark_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_content_copy
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_content_copy_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_date_range
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_date_range_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_delete
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_delete_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_done_all
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_done_all_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_drag_indicator
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_drag_indicator_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_edit
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_edit_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_edit_note
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_edit_note_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_error
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_error_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_event_available
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_event_available_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_expand_more
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_expand_more_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_explore
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_explore_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_favorite
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_favorite_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_group
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_group_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_home
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_home_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_insights
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_insights_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_library_books
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_library_books_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_live_tv
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_live_tv_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_lock
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_lock_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_menu_book
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_menu_book_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_more_vert
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_more_vert_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_notifications
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_notifications_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_open_in_new
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_open_in_new_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_pause_circle
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_pause_circle_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_person
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_person_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_play_arrow
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_play_arrow_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_play_circle
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_play_circle_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_public
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_public_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_remove
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_remove_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_replay
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_replay_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_schedule
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_schedule_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_search
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_search_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_sell
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_sell_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_sentiment_dissatisfied
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_sentiment_dissatisfied_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_sentiment_neutral
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_sentiment_neutral_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_sentiment_satisfied
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_sentiment_satisfied_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_settings
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_settings_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_share
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_share_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_smart_display
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_smart_display_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_sort
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_sort_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_star
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_star_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_star_half
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_star_half_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_stop_circle
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_stop_circle_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_theaters
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_theaters_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_timelapse
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_timelapse_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_video_library
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_video_library_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_view_agenda
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_view_agenda_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_view_list
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_view_list_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_visibility
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_visibility_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_visibility_off
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_visibility_off_fill
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_wifi_off
import dev.vlamikx.anikanso.core.designsystem.generated.resources.symbol_wifi_off_fill
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/**
 * Every icon of the app, one entry per meaning, so an icon means the same thing on every screen (ADR-0074). Draw no
 * other; importing Material's own icons fails `[AF-UI-04]`.
 *
 * Each entry has two styles: outlined while idle or unselected, and filled while selected or on. An icon with no
 * words beside it needs a name: give it one with `Hint`, `ControlHint` or a component built on them.
 *
 * They are Google's Material Symbols Rounded at weight 400, grade 0 and optical size 24. To add one, save its two files
 * from `https://fonts.gstatic.com/s/i/short-term/release/materialsymbolsrounded/<symbol>/default/24px.xml`, and
 * `…/<symbol>/fill1/24px.xml`, as `symbol_<symbol>.xml` and `symbol_<symbol>_fill.xml`. Then drop `android:tint` and
 * give the paths the colour `#FF000000`: Compose reads no Android theme or colour resource.
 */
enum class AppIcons(internal val outlined: DrawableResource, internal val filled: DrawableResource) {
    // Values
    Episodes(Res.drawable.symbol_smart_display, Res.drawable.symbol_smart_display_fill),
    Chapters(Res.drawable.symbol_menu_book, Res.drawable.symbol_menu_book_fill),
    Volumes(Res.drawable.symbol_library_books, Res.drawable.symbol_library_books_fill),

    /** The Viewer's own score, and nothing else. */
    OwnScore(Res.drawable.symbol_star, Res.drawable.symbol_star_fill),

    /** AniList's average, its `weightedScore`. Material draws a half star the same in both styles. */
    AverageScore(Res.drawable.symbol_star_half, Res.drawable.symbol_star_half_fill),
    MeanScore(Res.drawable.symbol_insights, Res.drawable.symbol_insights_fill),
    Popularity(Res.drawable.symbol_group, Res.drawable.symbol_group_fill),

    /** A count of favourites, and the heart that makes something a Favourite. */
    Favourite(Res.drawable.symbol_favorite, Res.drawable.symbol_favorite_fill),
    Airing(Res.drawable.symbol_schedule, Res.drawable.symbol_schedule_fill),
    Titles(Res.drawable.symbol_collections_bookmark, Res.drawable.symbol_collections_bookmark_fill),
    TimeWatched(Res.drawable.symbol_timelapse, Res.drawable.symbol_timelapse_fill),

    // Entry fields

    /** The count of rewatches or rereads, and the status Rewatching or Rereading. */
    Rewatching(Res.drawable.symbol_replay, Res.drawable.symbol_replay_fill),
    StartedDate(Res.drawable.symbol_calendar_today, Res.drawable.symbol_calendar_today_fill),
    CompletedDate(Res.drawable.symbol_event_available, Res.drawable.symbol_event_available_fill),
    Notes(Res.drawable.symbol_edit_note, Res.drawable.symbol_edit_note_fill),
    CustomLists(Res.drawable.symbol_checklist, Res.drawable.symbol_checklist_fill),

    /** Hides an entry from the status lists. */
    Hide(Res.drawable.symbol_visibility_off, Res.drawable.symbol_visibility_off_fill),
    Private(Res.drawable.symbol_lock, Res.drawable.symbol_lock_fill),
    CaughtUp(Res.drawable.symbol_done_all, Res.drawable.symbol_done_all_fill),

    /** Removes an entry, or a row of the Inbox. */
    Delete(Res.drawable.symbol_delete, Res.drawable.symbol_delete_fill),
    Decrease(Res.drawable.symbol_remove, Res.drawable.symbol_remove_fill),
    Increase(Res.drawable.symbol_add, Res.drawable.symbol_add_fill),

    // Statuses

    /** Watching or Reading. */
    Watching(Res.drawable.symbol_play_circle, Res.drawable.symbol_play_circle_fill),
    Planning(Res.drawable.symbol_bookmark, Res.drawable.symbol_bookmark_fill),
    Completed(Res.drawable.symbol_check_circle, Res.drawable.symbol_check_circle_fill),
    Paused(Res.drawable.symbol_pause_circle, Res.drawable.symbol_pause_circle_fill),
    Dropped(Res.drawable.symbol_stop_circle, Res.drawable.symbol_stop_circle_fill),

    // Filters
    Format(Res.drawable.symbol_theaters, Res.drawable.symbol_theaters_fill),
    ReleaseStatus(Res.drawable.symbol_live_tv, Res.drawable.symbol_live_tv_fill),
    GenresAndTags(Res.drawable.symbol_sell, Res.drawable.symbol_sell_fill),
    Year(Res.drawable.symbol_date_range, Res.drawable.symbol_date_range_fill),
    Country(Res.drawable.symbol_public, Res.drawable.symbol_public_fill),

    /** The Library: its destination, and the filter "In my Library". */
    Library(Res.drawable.symbol_video_library, Res.drawable.symbol_video_library_fill),
    Sort(Res.drawable.symbol_sort, Res.drawable.symbol_sort_fill),

    // Scores
    Disliked(Res.drawable.symbol_sentiment_dissatisfied, Res.drawable.symbol_sentiment_dissatisfied_fill),

    /** The middle Smileys score. AniList's average is [AverageScore]. */
    Average(Res.drawable.symbol_sentiment_neutral, Res.drawable.symbol_sentiment_neutral_fill),
    Liked(Res.drawable.symbol_sentiment_satisfied, Res.drawable.symbol_sentiment_satisfied_fill),

    /** Clears a score or a field's text, or closes a picture that takes the whole window. */
    Clear(Res.drawable.symbol_close, Res.drawable.symbol_close_fill),

    // Chrome
    Home(Res.drawable.symbol_home, Res.drawable.symbol_home_fill),
    Discover(Res.drawable.symbol_explore, Res.drawable.symbol_explore_fill),
    Profile(Res.drawable.symbol_person, Res.drawable.symbol_person_fill),
    Inbox(Res.drawable.symbol_notifications, Res.drawable.symbol_notifications_fill),
    Search(Res.drawable.symbol_search, Res.drawable.symbol_search_fill),
    Settings(Res.drawable.symbol_settings, Res.drawable.symbol_settings_fill),
    Back(Res.drawable.symbol_arrow_back, Res.drawable.symbol_arrow_back_fill),
    SeeAll(Res.drawable.symbol_arrow_forward, Res.drawable.symbol_arrow_forward_fill),

    /** The overflow menu. */
    More(Res.drawable.symbol_more_vert, Res.drawable.symbol_more_vert_fill),
    OpenDropdown(Res.drawable.symbol_arrow_drop_down, Res.drawable.symbol_arrow_drop_down_fill),

    /** Unfolds more of what is above it. Turned round, it folds it again. */
    Expand(Res.drawable.symbol_expand_more, Res.drawable.symbol_expand_more_fill),
    Previous(Res.drawable.symbol_chevron_left, Res.drawable.symbol_chevron_left_fill),
    Next(Res.drawable.symbol_chevron_right, Res.drawable.symbol_chevron_right_fill),

    /** Starts putting a list in order. */
    EditOrder(Res.drawable.symbol_edit, Res.drawable.symbol_edit_fill),
    DragHandle(Res.drawable.symbol_drag_indicator, Res.drawable.symbol_drag_indicator_fill),

    /** An episode that has aired, or a selected chip. */
    Done(Res.drawable.symbol_check, Res.drawable.symbol_check_fill),
    ShowToken(Res.drawable.symbol_visibility, Res.drawable.symbol_visibility_fill),

    /** Material's pair of [ShowToken], and the one glyph two meanings share. */
    HideToken(Res.drawable.symbol_visibility_off, Res.drawable.symbol_visibility_off_fill),
    Copy(Res.drawable.symbol_content_copy, Res.drawable.symbol_content_copy_fill),
    OpenInBrowser(Res.drawable.symbol_open_in_new, Res.drawable.symbol_open_in_new_fill),

    /** Starts a trailer. The status Watching is [Watching]. */
    Play(Res.drawable.symbol_play_arrow, Res.drawable.symbol_play_arrow_fill),

    /** Hands a link to another app. */
    Share(Res.drawable.symbol_share, Res.drawable.symbol_share_fill),
    StandardLayout(Res.drawable.symbol_view_agenda, Res.drawable.symbol_view_agenda_fill),
    CompactLayout(Res.drawable.symbol_view_list, Res.drawable.symbol_view_list_fill),

    /** Changes that AniList doesn't have yet. */
    WaitingToSync(Res.drawable.symbol_cloud_upload, Res.drawable.symbol_cloud_upload_fill),

    // The state component
    Offline(Res.drawable.symbol_wifi_off, Res.drawable.symbol_wifi_off_fill),
    ServerDown(Res.drawable.symbol_cloud_off, Res.drawable.symbol_cloud_off_fill),
    Error(Res.drawable.symbol_error, Res.drawable.symbol_error_fill),
    ;

    /** This icon, [filled] while what it stands for is selected or on, and outlined otherwise. */
    @Composable
    fun painter(filled: Boolean = false): Painter = painterResource(if (filled) this.filled else outlined)
}

/** Every icon, outlined and filled. */
@FormFactorPreviews
@Composable
internal fun AppIconsPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            FlowRow(
                modifier = Modifier.padding(AniKansoTheme.spacing.medium),
                horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
                verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
            ) {
                AppIcons.entries.forEach { icon ->
                    Row {
                        Icon(icon.painter(), contentDescription = null)
                        Icon(
                            icon.painter(filled = true),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}
