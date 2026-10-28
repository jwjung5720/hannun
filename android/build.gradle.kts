// Root project intentionally has no build logic. Shared configuration lives in buildSrc convention plugins.

tasks.register("verifyChallenges") {
    group = "verification"
    description = "Validate independently bundled challenge content."
    dependsOn(":core:data:verifyChallenges")
}

tasks.register("verifyContent") {
    group = "verification"
    description = "Validate the bundled content pack. Also runs as part of :core:data:check."
    dependsOn(":core:data:verifyContent")
}

tasks.register("verifyLocalization") {
    group = "verification"
    description = "Validate English and Japanese source resources and localization policy."
    dependsOn(":core:l10n:verifyLocalization")
}
