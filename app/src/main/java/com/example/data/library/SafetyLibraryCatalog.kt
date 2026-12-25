package com.example.data.library

object SafetyLibraryCatalog {
    val bundledItems: List<SafetyLibraryItem> by lazy {
        SafetyLibraryPostersCatalog.items +
            SafetyLibraryTbtCatalog.items +
            SafetyLibraryGlossaryAndChecklistsCatalog.items
    }
}
