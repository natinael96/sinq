package com.sinq.app.model

import kotlinx.serialization.Serializable

/** One page of the tour: a release, and the few things in it worth knowing. In English only. */
@Serializable
data class TourPage(
    val version: String = "",
    val title: String = "",
    val points: List<String> = emptyList(),
    /** The page of the app to go and see. */
    val route: String? = null,
)

/** The tour shown once from [versionCode] on. */
@Serializable
data class Tour(
    val versionCode: Int = 0,
    val version: String = "",
    val pages: List<TourPage> = emptyList(),
)

/** assets/content/tour/tour.json */
@Serializable
data class TourContent(
    val contentVersion: Int = 1,
    val tours: List<Tour> = emptyList(),
)
