package app.katari.tools.uikitgallery.stories

import app.katari.tools.uikitgallery.story.StoryGroup

/** Every story of the gallery, in the order its list shows them. */
val StoryGroups: List<StoryGroup> = listOf(
    StoryGroup("Foundations", ThemeStories + FoundationStories),
    StoryGroup("Buttons and chips", ButtonStories),
    StoryGroup("Choices and input", ControlStories + FieldStories),
    StoryGroup("Rows", RowStories + SettingMarkStories + SelectionStories),
    StoryGroup("Entries", EntryStories + TitleCoverStories + ShelfStories + OpeningCoverStories),
    StoryGroup("Containers", SurfaceStories + BackdropStories),
    StoryGroup("Dashboards", DashboardStories),
    StoryGroup("Feedback", FeedbackStories),
    StoryGroup("Bars and navigation", NavigationStories),
    StoryGroup("Sheets, dialogs and menus", OverlayStories),
    StoryGroup("Media, readers and players", MediaStories + PageStories),
    StoryGroup("Screens", ScreenStories + LayoutStories),
)
