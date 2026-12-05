package com.devbot.potfolio.core.model

data class Handle(val label: String, val url: String?)

data class Profile(
    val name: String,
    val role: String,
    val company: String,
    val city: String,
    val availability: String,
    val disciplines: String,
    val revision: String,
    val headline: String,
    val headlineAccent: String,
    val story: String,
    val email: String,
    val github: Handle,
    val linkedin: Handle,
    val medium: Handle,
    val resumeUrl: String?,
    val year: String,
)

/** One of the ideas I build by, shown in the prologue. */
data class Principle(val title: String, val body: String)
