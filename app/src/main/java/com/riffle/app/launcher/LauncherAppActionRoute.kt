package com.riffle.app.launcher

internal sealed interface LauncherAppActionRoute {
    data class LaunchApp(
        val action: LauncherShellAction.LaunchApp,
    ) : LauncherAppActionRoute

    data class LaunchAppShortcut(
        val action: LauncherShellAction.LaunchAppShortcut,
    ) : LauncherAppActionRoute

    data class SearchWeb(
        val action: LauncherShellAction.SearchWeb,
    ) : LauncherAppActionRoute

    data class OpenAppInfo(
        val action: LauncherShellAction.OpenAppInfo,
    ) : LauncherAppActionRoute

    /** Something a Summon shortcut opens: a link, or a pair. */
    data class SummonShortcut(
        val action: LauncherShellAction,
    ) : LauncherAppActionRoute

    data class UninstallApp(
        val action: LauncherShellAction.UninstallApp,
    ) : LauncherAppActionRoute

    data class AddAppToHome(
        val action: LauncherShellAction.AddAppToHome,
    ) : LauncherAppActionRoute

    data class RequestAddWidget(
        val action: LauncherShellAction.RequestAddWidget,
    ) : LauncherAppActionRoute

    data object RefreshInstalledApps : LauncherAppActionRoute

    data class AppVisibilityState(
        val action: LauncherShellAction,
    ) : LauncherAppActionRoute

    data class AppListState(
        val action: LauncherShellAction,
    ) : LauncherAppActionRoute

    data class WidgetPickerState(
        val action: LauncherShellAction,
    ) : LauncherAppActionRoute
}

internal fun LauncherShellAction.launcherAppActionRoute(): LauncherAppActionRoute? =
    when (this) {
        is LauncherShellAction.LaunchApp -> LauncherAppActionRoute.LaunchApp(this)
        is LauncherShellAction.LaunchAppShortcut -> LauncherAppActionRoute.LaunchAppShortcut(this)
        is LauncherShellAction.SearchWeb -> LauncherAppActionRoute.SearchWeb(this)
        is LauncherShellAction.OpenAppInfo -> LauncherAppActionRoute.OpenAppInfo(this)
        is LauncherShellAction.OpenSummonLink,
        is LauncherShellAction.LaunchAppPair,
        -> LauncherAppActionRoute.SummonShortcut(this)
        is LauncherShellAction.UninstallApp -> LauncherAppActionRoute.UninstallApp(this)
        is LauncherShellAction.AddAppToHome -> LauncherAppActionRoute.AddAppToHome(this)
        is LauncherShellAction.RequestAddWidget -> LauncherAppActionRoute.RequestAddWidget(this)
        LauncherShellAction.RefreshInstalledApps -> LauncherAppActionRoute.RefreshInstalledApps
        is LauncherShellAction.HideApp,
        is LauncherShellAction.UnhideApp,
        -> LauncherAppActionRoute.AppVisibilityState(this)

        is LauncherShellAction.AppDrawerQueryChanged,
        is LauncherShellAction.AppDrawerProfileFilterSelected,
        is LauncherShellAction.SearchQueryChanged,
        is LauncherShellAction.SearchProfileFilterSelected,
        is LauncherShellAction.ToggleSearchContentFilter,
        is LauncherShellAction.ToggleSearchProfileFilter,
        LauncherShellAction.ResetSearchFilters,
        -> LauncherAppActionRoute.AppListState(this)

        LauncherShellAction.OpenWidgetPicker,
        LauncherShellAction.OpenWidgetPickerForDockPanel,
        LauncherShellAction.CloseWidgetPicker,
        is LauncherShellAction.OpenWidgetPickerForStack,
        is LauncherShellAction.OpenWidgetStackEditor,
        LauncherShellAction.CloseWidgetStackEditor,
        is LauncherShellAction.ConfirmRemoveWidgetStack,
        LauncherShellAction.DismissRemoveWidgetStack,
        -> LauncherAppActionRoute.WidgetPickerState(this)

        else -> null
    }
