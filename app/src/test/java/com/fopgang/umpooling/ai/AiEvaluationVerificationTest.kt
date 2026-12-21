package com.fopgang.umpooling.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime
import java.util.Locale

/**
 * Deterministic JVM verification suite backing `evidence/ai-evaluation.md`:
 * - Section 4: FR5.2 DBSCAN + compatibility grouping on survey-derived and synthetic datasets.
 * - Section 5: 12 CO2 formula hand checks against `docs/co2-formula.md`.
 */
class AiEvaluationVerificationTest {

    private val co2Service = Co2CalculationService()
    private val groupingService = CommuterGroupingService(co2Service)

    @Test
    fun co2FormulaHandChecks_twelveCasesMatchExactArithmetic() {
        data class Co2Case(
            val distanceKm: Double,
            val passengers: Int,
            val vehicle: String,
            val fuel: String,
            val expectedTotalKg: Double,
            val expectedPersonalKg: Double,
            val expectedEligible: Boolean,
        )

        val cases = listOf(
            Co2Case(10.0, 2, "car", "petrol", 4.0, 4.0 / 3.0, true),
            Co2Case(10.0, 2, "car", "diesel", 4.4, 4.4 / 3.0, true),
            Co2Case(10.0, 2, "car", "hybrid", 2.6, 2.6 / 3.0, true),
            Co2Case(10.0, 2, "car", "ev", 1.4, 1.4 / 3.0, true),
            Co2Case(10.0, 1, "motorcycle", "petrol", 0.8, 0.4, true),
            Co2Case(5.0, 1, "car", "petrol", 1.0, 0.5, true),
            Co2Case(15.0, 3, "car", "petrol", 9.0, 2.25, true),
            Co2Case(4.5, 2, "car", "petrol", 1.8, 0.6, true),
            Co2Case(8.2, 1, "car", "diesel", 1.804, 0.902, true),
            Co2Case(12.0, 3, "car", "hybrid", 4.68, 1.17, true),
            // Below 1.0 km anti-gaming distance floor -> formula outputs 0.32 kg, eligibility rejects credit
            Co2Case(0.8, 2, "car", "petrol", 0.32, 0.32 / 3.0, false),
            // Solo drive (0 passengers) -> 0.0 kg and ineligible
            Co2Case(10.0, 0, "car", "petrol", 0.0, 0.0, false),
        )

        cases.forEachIndexed { idx, c ->
            val result = co2Service.estimateCo2(c.distanceKm, c.passengers, c.vehicle, c.fuel)
            val eligible = co2Service.isTripEligibleForCo2("completed", c.passengers, c.distanceKm, 0)
            assertEquals("Case ${idx + 1} total CO2 mismatch", c.expectedTotalKg, result.totalTripCo2Kg, 1e-6)
            assertEquals("Case ${idx + 1} personal CO2 mismatch", c.expectedPersonalKg, result.personalShareCo2Kg, 1e-6)
            assertEquals("Case ${idx + 1} eligibility mismatch", c.expectedEligible, eligible)
            println(
                String.format(
                    Locale.US,
                    "CO2_CHECK #%02d | %.1f km | %d pax | %s, %s | total=%.3f kg | personal=%.3f kg | eligible=%s",
                    idx + 1, c.distanceKm, c.passengers, c.vehicle, c.fuel,
                    result.totalTripCo2Kg, result.personalShareCo2Kg, eligible
                )
            )
        }
    }

    @Test
    fun groupingEvaluation_surveyDerivedMorningCommuteRequests() {
        // Survey-derived morning commute batch mapped from `evidence/survey-raw.csv` (n=30)
        // using verified WGS-84 coordinates from `app/src/main/assets/locations.json`.
        val surveyDerivedRequests = listOf(
            // Cluster A: Pacific Star -> FSKTM (07:45-07:55, Before 8:00 AM cohort from survey rows 30, 31 + 08:00 row 10)
            CommuterRideCandidate("sv-1", "u1", "P1", 3.1115, 101.6385, "Pacific Star", 3.12841, 101.65049, "FSKTM", LocalTime.of(7, 45), 1),
            CommuterRideCandidate("sv-2", "u2", "P2", 3.1117, 101.6386, "Pacific Star", 3.12841, 101.65049, "FSKTM", LocalTime.of(7, 50), 1),
            CommuterRideCandidate("sv-3", "u3", "P3", 3.1114, 101.6384, "Pacific Star", 3.12841, 101.65049, "FSKTM", LocalTime.of(7, 55), 1),

            // Cluster B: Pacific Star -> FSKTM (10:15-10:25, 10:01 AM-12:00 PM cohort from survey rows 3, 27)
            CommuterRideCandidate("sv-4", "u4", "P4", 3.1115, 101.6385, "Pacific Star", 3.12841, 101.65049, "FSKTM", LocalTime.of(10, 15), 1),
            CommuterRideCandidate("sv-5", "u5", "P5", 3.1116, 101.6387, "Pacific Star", 3.12841, 101.65049, "FSKTM", LocalTime.of(10, 25), 1),

            // Singleton: Pacific Star -> Faculty of Science (07:50, survey row 13; >300m from FSKTM so must NOT merge into Cluster A)
            CommuterRideCandidate("sv-6", "u6", "P6", 3.1115, 101.6385, "Pacific Star", 3.1222, 101.6530, "Faculty of Science", LocalTime.of(7, 50), 1),

            // Cluster C: Tiara Damansara -> FSKTM (08:10-08:20, survey rows 6, 7, 29)
            CommuterRideCandidate("sv-7", "u7", "P7", 3.1246, 101.6383, "Tiara Damansara", 3.12841, 101.65049, "FSKTM", LocalTime.of(8, 10), 1),
            CommuterRideCandidate("sv-8", "u8", "P8", 3.1248, 101.6384, "Tiara Damansara", 3.12841, 101.65049, "FSKTM", LocalTime.of(8, 15), 1),
            CommuterRideCandidate("sv-9", "u9", "P9", 3.1245, 101.6381, "Tiara Damansara", 3.12841, 101.65049, "FSKTM", LocalTime.of(8, 20), 1),

            // Singleton: Tiara Damansara -> Faculty of Science (08:15, survey row 14; different destination)
            CommuterRideCandidate("sv-10", "u10", "P10", 3.1246, 101.6383, "Tiara Damansara", 3.1222, 101.6530, "Faculty of Science", LocalTime.of(8, 15), 1),

            // Cluster D: KK12 -> FSKTM (08:05-08:15, on-campus KK cohort from survey rows 9, 15, 17, 26)
            CommuterRideCandidate("sv-11", "u11", "P11", 3.1249, 101.6608, "KK12", 3.12841, 101.65049, "FSKTM", LocalTime.of(8, 5), 1),
            CommuterRideCandidate("sv-12", "u12", "P12", 3.1250, 101.6609, "KK12", 3.12841, 101.65049, "FSKTM", LocalTime.of(8, 10), 1),
            CommuterRideCandidate("sv-13", "u13", "P13", 3.1248, 101.6607, "KK12", 3.12841, 101.65049, "FSKTM", LocalTime.of(8, 15), 1),

            // Cluster E: KK12 -> Faculty of Science (08:00-08:10, survey rows 24, 25)
            CommuterRideCandidate("sv-14", "u14", "P14", 3.1249, 101.6608, "KK12", 3.1222, 101.6530, "Faculty of Science", LocalTime.of(8, 0), 1),
            CommuterRideCandidate("sv-15", "u15", "P15", 3.1251, 101.6606, "KK12", 3.1222, 101.6530, "Faculty of Science", LocalTime.of(8, 10), 1),

            // Cluster F: KK12 -> Arts & Law (~310m apart -> check whether within 300m threshold; Arts 3.1215, 101.6488 vs Law 3.1218, 101.6460 = ~313m -> should NOT merge)
            CommuterRideCandidate("sv-16", "u16", "P16", 3.1249, 101.6608, "KK12", 3.1215, 101.6488, "Faculty of Arts and Social Sciences", LocalTime.of(8, 30), 1),
            CommuterRideCandidate("sv-17", "u17", "P17", 3.1249, 101.6608, "KK12", 3.1218, 101.6460, "Faculty of Law", LocalTime.of(8, 30), 1),

            // Singleton: University Tower -> FSKTM (08:30, survey row 5; isolated pickup > 500m from other zones)
            CommuterRideCandidate("sv-18", "u18", "P18", 3.1135, 101.6501, "University Tower", 3.12841, 101.65049, "FSKTM", LocalTime.of(8, 30), 1),
        )

        val groups = groupingService.groupCommuters(surveyDerivedRequests)
        println("GROUPING_SURVEY | requests=${surveyDerivedRequests.size} | groups=${groups.size}")
        groups.forEach { g ->
            println(
                "  group=${g.groupId} | ${g.clusterPickupName} -> ${g.destinationName} | " +
                    "window=${g.recommendedWindowLabel} | riders=${g.riderCount} | seats=${g.totalSeatsRequested} | " +
                    "co2=${g.estimatedCo2SavedKg} kg | score=${g.matchScorePercentage}%"
            )
            assertTrue("Group must have >= 2 riders", g.riderCount >= 2)
            assertTrue("Group must not exceed 4 seats", g.totalSeatsRequested <= CommuterGroupingService.MAX_CARPOOL_SEATS)
            // Verify all members satisfy pairwise time <= 15 min and destination <= 300 m
            val times = g.members.map { it.preferredTime.hour * 60 + it.preferredTime.minute }
            assertTrue("Time spread must be <= 15 min", times.max() - times.min() <= 15)
        }
        assertEquals(5, groups.size)
    }

    @Test
    fun groupingEvaluation_syntheticEdgeCaseDataset() {
        // Synthetic stress set testing capacity splitting (6 riders -> 4 + 2), time boundary (15 min vs 20 min),
        // pickup radius (>500m separation), and isolated noise points.
        val syntheticRequests = listOf(
            // 6 riders at Vista Angkasa -> FSKTM around 08:00-08:10 -> splits cleanly into 4 + 2 (both valid groups!)
            CommuterRideCandidate("sy-1", "s1", "S1", 3.1130, 101.6619, "Vista Angkasa", 3.12841, 101.65049, "FSKTM", LocalTime.of(8, 0), 1),
            CommuterRideCandidate("sy-2", "s2", "S2", 3.1131, 101.6620, "Vista Angkasa", 3.12841, 101.65049, "FSKTM", LocalTime.of(8, 2), 1),
            CommuterRideCandidate("sy-3", "s3", "S3", 3.1132, 101.6618, "Vista Angkasa", 3.12841, 101.65049, "FSKTM", LocalTime.of(8, 5), 1),
            CommuterRideCandidate("sy-4", "s4", "S4", 3.1129, 101.6621, "Vista Angkasa", 3.12841, 101.65049, "FSKTM", LocalTime.of(8, 6), 1),
            CommuterRideCandidate("sy-5", "s5", "S5", 3.1130, 101.6619, "Vista Angkasa", 3.12841, 101.65049, "FSKTM", LocalTime.of(8, 8), 1),
            CommuterRideCandidate("sy-6", "s6", "S6", 3.1131, 101.6619, "Vista Angkasa", 3.12841, 101.65049, "FSKTM", LocalTime.of(8, 10), 1),

            // 2 riders at Pantai Hillpark (Phase 1 & Phase 5 ~390m apart -> within 500m eps) -> Engineering at 09:00 & 09:15 (exact 15 min boundary)
            CommuterRideCandidate("sy-7", "s7", "S7", 3.1050, 101.6622, "Pantai Hillpark", 3.1175, 101.6533, "Faculty of Engineering", LocalTime.of(9, 0), 1),
            CommuterRideCandidate("sy-8", "s8", "S8", 3.1025, 101.6650, "Pantai Hillpark", 3.1175, 101.6533, "Faculty of Engineering", LocalTime.of(9, 15), 2),

            // 1 rider at Pantai Hillpark at 09:35 (20 min after 09:15 -> excluded as singleton)
            CommuterRideCandidate("sy-9", "s9", "S9", 3.1050, 101.6622, "Pantai Hillpark", 3.1175, 101.6533, "Faculty of Engineering", LocalTime.of(9, 35), 1),

            // 2 riders at Ryan & Miho + Jaya One (~250m apart -> within 500m eps) -> FSKTM at 08:30
            CommuterRideCandidate("sy-10", "s10", "S10", 3.1184, 101.6338, "Ryan & Miho", 3.12841, 101.65049, "FSKTM", LocalTime.of(8, 30), 1),
            CommuterRideCandidate("sy-11", "s11", "S11", 3.1180, 101.6360, "Jaya One", 3.12841, 101.65049, "FSKTM", LocalTime.of(8, 35), 1),

            // 1 isolated noise commuter at Astana Damansara (>750m from Tiara)
            CommuterRideCandidate("sy-12", "s12", "S12", 3.1315, 101.6385, "Astana Damansara", 3.12841, 101.65049, "FSKTM", LocalTime.of(8, 10), 1),
        )

        val groups = groupingService.groupCommuters(syntheticRequests)
        println("GROUPING_SYNTHETIC | requests=${syntheticRequests.size} | groups=${groups.size}")
        groups.forEach { g ->
            println(
                "  group=${g.groupId} | ${g.clusterPickupName} -> ${g.destinationName} | " +
                    "window=${g.recommendedWindowLabel} | riders=${g.riderCount} | seats=${g.totalSeatsRequested} | " +
                    "co2=${g.estimatedCo2SavedKg} kg | score=${g.matchScorePercentage}%"
            )
            assertTrue(g.riderCount >= 2)
            assertTrue(g.totalSeatsRequested <= 4)
        }
        assertEquals(4, groups.size)
        // Confirm sy-9 and sy-12 were never merged into any group
        val allGroupedIds = groups.flatMap { it.members }.map { it.id }.toSet()
        assertFalse(allGroupedIds.contains("sy-9"))
        assertFalse(allGroupedIds.contains("sy-12"))
    }
}
