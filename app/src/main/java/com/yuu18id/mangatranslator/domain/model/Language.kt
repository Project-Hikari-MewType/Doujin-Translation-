package com.yuu18id.mangatranslator.domain.model

enum class Language(val displayName: String, val code: String, val nativeName: String) {
    ENG("English", "ENG", "English"),
    JPN("Japanese", "JPN", "日本語"),
    CHS("Simplified Chinese", "CHS", "简体中文"),
    CHT("Traditional Chinese", "CHT", "繁體中文"),
    KOR("Korean", "KOR", "한국어"),
    FRA("French", "FRA", "Français"),
    DEU("German", "DEU", "Deutsch"),
    ESP("Spanish", "ESP", "Español"),
    IND("Indonesian", "IND", "Bahasa Indonesia"),
    ITA("Italian", "ITA", "Italiano"),
    POR("Portuguese", "POR", "Português"),
    RUS("Russian", "RUS", "Русский"),
    VIE("Vietnamese", "VIE", "Tiếng Việt"),
    ARA("Arabic", "ARA", "العربية"),
    THA("Thai", "THA", "ไทย"),
    TUR("Turkish", "TUR", "Türkçe"),
    UKR("Ukrainian", "UKR", "Українська"),
    POL("Polish", "POL", "Polski"),
    NLD("Dutch", "NLD", "Nederlands"),
    CSY("Czech", "CSY", "Čeština"),
    HUN("Hungarian", "HUN", "Magyar"),
    ELL("Greek", "ELL", "Ελληνικά"),
    SWE("Swedish", "SWE", "Svenska"),
    ROM("Romanian", "ROM", "Română"),
    HRV("Croatian", "HRV", "Hrvatski");

    /**
     * Whether comic panels/lines for this source language are normally read
     * right-to-left. Used to preserve correct reading order during OCR merging.
     */
    val isRightToLeft: Boolean
        get() = this == JPN || this == CHS || this == CHT || this == ARA

    /**
     * Whether this language normally uses the Latin alphabet. Latin-script
     * sources are routed to the dedicated Latin OCR model, which is trained
     * on English and other Latin-alphabet text.
     */
    val isLatinScript: Boolean
        get() = this == ENG || this == FRA || this == DEU || this == ESP ||
            this == IND || this == ITA || this == POR || this == VIE ||
            this == TUR || this == POL || this == NLD || this == CSY ||
            this == HUN || this == SWE || this == ROM || this == HRV
}
