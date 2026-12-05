/*
 * // Copyright (c) 2021 Andrew Stephens. All rights reserved.
 * // Licensed under the MIT License. See LICENSE file in the project root for full license information.
 */

package com.drewcodesit.afiexplorer.utils.filter

import com.drewcodesit.afiexplorer.models.OrgFilter


// The fixed set of filter choices offered in the filter sheet, grouped as the UI shows them.
// Each [OrgFilter.orgCode] is matched against publication data by [PublicationSearch].
object FilterCatalog {

    private const val LEVEL_MAJCOM = "Major Command"
    private const val LEVEL_SPACE_FORCE = "United States Space Force"
    private const val LEVEL_BASE = "Base"

    // Major command whose display name and code are the same, e.g. "ACC"
    private fun majcom(code: String) = OrgFilter(code, code, LEVEL_MAJCOM)

    private fun spaceForce(displayName: String, code: String) =
        OrgFilter(displayName, code, LEVEL_SPACE_FORCE)

    // Base whose code is its name without spaces or periods ("Altus AFB" -> "AltusAFB").
    // Matching ignores case, so only spelling and punctuation matter.
    // Pass a code explicitly when the data uses something different.
    private fun base(
        name: String,
        code: String = name.filterNot { it == ' ' || it == '.' }
    ) = OrgFilter(name, code, LEVEL_BASE)

    val departments = listOf(
        OrgFilter("Department of Defense", "DoD", rescindLevel = "DoD"),
        OrgFilter("Headquarters Air Force", "HAF", rescindLevel = "Departmental"),
        OrgFilter("Headquarters Space Force", "USSF", rescindLevel = LEVEL_SPACE_FORCE),
        OrgFilter("LeMay Center (Doctrine)", "LeMay Center", rescindLevel = "LeMay Center")
    )

    val commands = listOf(
        majcom("ACC"),
        majcom("AMC"),
        majcom("AETC"),
        majcom("PACAF"),
        majcom("USAFE-AFAFRICA"),
        majcom("AFGSC"),
        majcom("AFMC"),
        majcom("AFRC"),
        majcom("AFSOC"),
        majcom("ANG"),
        spaceForce("SF/CFC", "CFC"),
        spaceForce("SF/SSC", "SSC"),
        spaceForce("SF/STARCOM", "STARCOM"),
        spaceForce("SF/S347", "COO"),
        spaceForce("SF/CSRO", "CSRO")
    )

    val bases = listOf(
        base("Altus AFB"),
        base("Arnold AFB"),
        base("Aviano AB"),
        base("Barksdale AFB"),
        base("Beale AFB"),
        base("Buckley SFB"),
        base("Cannon AFB"),
        base("Cheyenne Mountain AS"),
        base("Columbus AFB"),
        base("Creech AFB"),
        base("Davis-Monthan AFB"),
        base("Dobbins ARB"),
        base("Dover AFB"),
        base("Dyess AFB"),
        base("Edwards AFB"),
        base("Eglin AFB"),
        base("Eielson AFB"),
        base("Ellsworth AFB"),
        base("Fairchild AFB"),
        base("Francis E. Warren AFB"),
        base("Goodfellow AFB"),
        base("Grand Forks AFB"),
        base("Hill AFB"),
        base("Holloman AFB"),
        base("Homestead ARB"),
        base("Hurlburt Field"),
        base("Incirlik AB"),
        base("Joint Base Anacostia-Bolling", "JBAB"),
        base("JB Andrews – NAF Washington DC", "JBAndrews-NAF Washington DC"),
        base("Joint Base Charleston", "JBCharleston"),
        base("Joint Base Elmendorf-Richardson", "JBElmendorf-Richardson"),
        base("Joint Base Langley-Eustis", "JBLangley-Eustis"),
        base("Joint Base Lewis-McChord", "JBLewis-McChord"),
        base("JB McGuire-Dix-Lakehurst"),
        base("JB Pearl Harbor-Hickam", "JBPearl Harbor-Hickam"),
        base("Joint Base San Antonio", "JBSA"),
        base("Kadena AB"),
        base("Keesler AFB"),
        base("Kirtland AFB"),
        base("Lajes Field"),
        base("RAF Lakenheath", "Lakenheath"),
        base("Laughlin AFB"),
        base("Little Rock AFB"),
        base("Los Angeles AFB"),
        base("Luke AFB"),
        base("MacDill AFB"),
        base("Malmstrom AFB"),
        base("March ARB"),
        base("Maxwell AFB"),
        base("McConnell AFB"),
        base("McGuire AFB"),
        base("Minot AFB"),
        base("Misawa AB"),
        base("Moody AFB"),
        base("Mountain Home AFB"),
        base("Nellis AFB"),
        base("Offutt AFB"),
        base("Osan AB", "Osan AB"),
        base("Patrick AFB", "Patrick AFB"),
        base("Peterson AFB"),
        base("Pope AAF", "POPEAA"),
        base("RAF Mildenhall"),
        base("Ramstein AB"),
        base("Robins AFB"),
        base("Schriever AFB"),
        base("Scott AFB"),
        base("Seymour Johnson AFB"),
        base("Shaw AFB"),
        base("Sheppard AFB"),
        base("SBD 1", "SBD 1"),
        base("Spangdahlem AB"),
        base("Thule AB"),
        base("Tinker AFB"),
        base("Travis AFB"),
        base("Tyndall AFB"),
        base("Vance AFB"),
        base("Whiteman AFB"),
        base("Wright-Patterson AFB", "WrightPattersonAFB"),
        base("Yokota AB")
    )

    private val all: List<OrgFilter> = departments + commands + bases

    // Returns the filter for an orgCode, or null for no filter or an unknown code
    fun findByValue(value: String?): OrgFilter? =
        value?.let { v -> all.firstOrNull { it.orgCode == v } }
}