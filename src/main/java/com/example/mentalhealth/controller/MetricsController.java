package com.example.mentalhealth.controller;

import com.example.mentalhealth.entity.Journal;
import com.example.mentalhealth.repository.JournalRepository;
import com.example.mentalhealth.repository.PatientRepository;
import com.example.mentalhealth.repository.TherapistRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * /api/metrics — Real computed metrics from TheraReflect's own database.
 *
 * Every number here is derived from actual user data, not hardcoded.
 * Designed to produce publishable, novel statistics for the research paper.
 */
@RestController
@RequestMapping("/api/metrics")
@RequiredArgsConstructor
public class MetricsController {

    private final JournalRepository   journalRepository;
    private final PatientRepository   patientRepository;
    private final TherapistRepository therapistRepository;

    // Matches percentage in breakdown strings e.g. "Sadness → Depression (82%)"
    private static final Pattern PCT_PATTERN = Pattern.compile("\\((\\d+)%\\)");

    @GetMapping
    public ResponseEntity<Map<String, Object>> getMetrics() {
        Map<String, Object> metrics = new LinkedHashMap<>();

        // ── 1. System Overview ─────────────────────────────────────────
        metrics.put("system_overview", buildSystemOverview());

        // ── 2. Diagnosis Distribution ──────────────────────────────────
        metrics.put("diagnosis_distribution", buildDiagnosisDistribution());

        // ── 3. Confidence Analysis ─────────────────────────────────────
        metrics.put("confidence_analysis", buildConfidenceAnalysis());

        // ── 4. Mood vs AI Sentiment Correlation ───────────────────────
        metrics.put("mood_ai_correlation", buildMoodSentimentCorrelation());

        // ── 5. Temporal Trends ─────────────────────────────────────────
        metrics.put("temporal_trends", buildTemporalTrends());

        // ── 6. Clinical Mapping Coverage ──────────────────────────────
        metrics.put("clinical_mapping_accuracy", buildMappingAccuracy());

        return ResponseEntity.ok(metrics);
    }

    // ================================================================== //
    //  1. System Overview
    // ================================================================== //

    private Map<String, Object> buildSystemOverview() {
        Map<String, Object> m = new LinkedHashMap<>();

        long totalJournals    = journalRepository.countTotal();
        long analysedJournals = journalRepository.countAnalysed();
        long totalPatients    = patientRepository.count();
        long totalTherapists  = therapistRepository.count();
        long activePatients   = journalRepository.countActivePatients();

        double analysisRate = totalJournals > 0
                ? Math.round((analysedJournals * 100.0 / totalJournals) * 10.0) / 10.0
                : 0.0;

        m.put("total_journals_saved",     totalJournals);
        m.put("journals_ai_analysed",     analysedJournals);
        m.put("ai_analysis_rate_pct",     analysisRate);
        m.put("total_patients",           totalPatients);
        m.put("total_therapists",         totalTherapists);
        m.put("patients_who_journalled",  activePatients);
        m.put("avg_journals_per_patient",
              activePatients > 0
                  ? Math.round((totalJournals * 10.0 / activePatients)) / 10.0
                  : 0);

        Double avgSentiment = journalRepository.avgSentimentScore();
        Double avgMood      = journalRepository.avgMoodScore();
        m.put("avg_ai_sentiment_score",   avgSentiment != null ? round2(avgSentiment) : "N/A");
        m.put("avg_self_reported_mood",   avgMood      != null ? round2(avgMood)      : "N/A");

        m.put("note", "All numbers computed live from TheraReflect's MySQL database.");
        return m;
    }

    // ================================================================== //
    //  2. Diagnosis Distribution
    //     Parses the stored breakdown strings to count clinical categories
    // ================================================================== //

    private Map<String, Object> buildDiagnosisDistribution() {
        List<String> allBreakdowns = journalRepository.findAllDetectedIssues();

        // Clinical category counts
        Map<String, Integer> categoryCounts = new LinkedHashMap<>();
        categoryCounts.put("Depression",          0);
        categoryCounts.put("Anxiety",             0);
        categoryCounts.put("Stress",              0);
        categoryCounts.put("Positive",            0);
        categoryCounts.put("Cognitive Distress",  0);
        categoryCounts.put("Addiction",           0);
        categoryCounts.put("General Observation", 0);

        for (String breakdown : allBreakdowns) {
            String primary = extractPrimaryCategory(breakdown);
            categoryCounts.merge(primary, 1, Integer::sum);
        }

        int total = allBreakdowns.size();

        // Build percentage breakdown
        List<Map<String, Object>> distribution = new ArrayList<>();
        categoryCounts.forEach((category, count) -> {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("category",  category);
            entry.put("count",     count);
            entry.put("pct",       total > 0 ? round2(count * 100.0 / total) : 0.0);
            distribution.add(entry);
        });

        // Sort descending by count
        distribution.sort((a, b) -> (Integer) b.get("count") - (Integer) a.get("count"));

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("total_analysed_entries", total);
        m.put("breakdown",              distribution);
        m.put("most_common_diagnosis",
              distribution.isEmpty() ? "N/A" : distribution.get(0).get("category"));
        m.put("note",
              "Distribution of primary clinical diagnoses across all journal entries. " +
              "These are the actual proportions observed in TheraReflect users, " +
              "not from any published dataset.");
        return m;
    }

    // ================================================================== //
    //  3. Confidence Analysis
    //     Extracts the % confidence from stored breakdown strings,
    //     groups into bands, and computes average per category.
    // ================================================================== //

    private Map<String, Object> buildConfidenceAnalysis() {
        List<Object[]> rows = journalRepository.findDiagnosisWithScores();

        List<Double> allConfidences = new ArrayList<>();
        Map<String, List<Double>> confByCategory = new LinkedHashMap<>();

        // Sentiment agreement: does AI sentiment direction agree with self-reported mood?
        int agreementCount = 0;
        int comparisonCount = 0;

        for (Object[] row : rows) {
            String breakdown    = (String)  row[0];
            Double sentimentScore = (Double) row[1];
            Object moodObj      =           row[2];

            if (breakdown == null) continue;

            // Extract confidence from first token e.g. "Sadness → Depression (82%)"
            Matcher m = PCT_PATTERN.matcher(breakdown);
            if (m.find()) {
                double conf = Double.parseDouble(m.group(1));
                allConfidences.add(conf);

                String cat = extractPrimaryCategory(breakdown);
                confByCategory.computeIfAbsent(cat, k -> new ArrayList<>()).add(conf);
            }

            // Sentiment agreement check
            if (sentimentScore != null && moodObj != null) {
                int moodScore = ((Number) moodObj).intValue();
                boolean aiPositive   = sentimentScore > 0;
                boolean userPositive = moodScore >= 6; // scale 1-9, 6+ = good
                if (aiPositive == userPositive) agreementCount++;
                comparisonCount++;
            }
        }

        // Overall confidence stats
        double avgConf = allConfidences.stream()
                .mapToDouble(Double::doubleValue).average().orElse(0);
        double minConf = allConfidences.stream()
                .mapToDouble(Double::doubleValue).min().orElse(0);
        double maxConf = allConfidences.stream()
                .mapToDouble(Double::doubleValue).max().orElse(0);

        // Confidence bands
        long high   = allConfidences.stream().filter(c -> c >= 70).count();
        long medium = allConfidences.stream().filter(c -> c >= 40 && c < 70).count();
        long low    = allConfidences.stream().filter(c -> c < 40).count();

        // Per-category average confidence
        Map<String, Double> avgConfByCategory = new LinkedHashMap<>();
        confByCategory.forEach((cat, confs) ->
                avgConfByCategory.put(cat,
                        round2(confs.stream().mapToDouble(Double::doubleValue).average().orElse(0))));

        double agreementRate = comparisonCount > 0
                ? round2(agreementCount * 100.0 / comparisonCount)
                : 0;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("entries_with_confidence_data", allConfidences.size());
        result.put("avg_model_confidence_pct",     round2(avgConf));
        result.put("min_confidence_pct",           round2(minConf));
        result.put("max_confidence_pct",           round2(maxConf));
        result.put("confidence_bands", Map.of(
                "high_70_plus",    high,
                "medium_40_to_70", medium,
                "low_under_40",    low
        ));
        result.put("avg_confidence_per_category",  avgConfByCategory);
        result.put("mood_ai_agreement_rate_pct",   agreementRate);
        result.put("mood_ai_comparisons_made",     comparisonCount);
        result.put("note",
                "Agreement rate measures how often the AI's sentiment direction " +
                "(positive/negative) matches the user's self-reported mood score. " +
                "This is a novel calibration metric specific to TheraReflect.");
        return result;
    }

    // ================================================================== //
    //  4. Mood vs AI Sentiment Correlation
    //     Pearson correlation between self-reported mood (1-9) and
    //     AI sentiment score (-1 to +1). Novel contribution.
    // ================================================================== //

    private Map<String, Object> buildMoodSentimentCorrelation() {
        List<Journal> journals = journalRepository.findWithBothScores();

        if (journals.isEmpty()) {
            return Map.of("note", "No entries with both mood score and sentiment score yet.");
        }

        double[] mood      = journals.stream().mapToDouble(j -> j.getMoodScore()).toArray();
        double[] sentiment = journals.stream().mapToDouble(j -> j.getSentimentScore()).toArray();
        int n = mood.length;

        // Pearson correlation
        double meanMood = Arrays.stream(mood).average().orElse(0);
        double meanSent = Arrays.stream(sentiment).average().orElse(0);

        double numerator = 0, denomMood = 0, denomSent = 0;
        for (int i = 0; i < n; i++) {
            double dm = mood[i] - meanMood;
            double ds = sentiment[i] - meanSent;
            numerator  += dm * ds;
            denomMood  += dm * dm;
            denomSent  += ds * ds;
        }
        double pearson = (denomMood == 0 || denomSent == 0)
                ? 0
                : numerator / Math.sqrt(denomMood * denomSent);

        // Bucketed scatter: mood 1-9 → avg AI sentiment
        Map<Integer, List<Double>> moodBuckets = new TreeMap<>();
        for (int i = 1; i <= 9; i++) moodBuckets.put(i, new ArrayList<>());
        for (Journal j : journals) {
            int bucket = Math.max(1, Math.min(9, j.getMoodScore()));
            moodBuckets.get(bucket).add(j.getSentimentScore());
        }

        Map<String, Object> scatter = new LinkedHashMap<>();
        moodBuckets.forEach((bucket, vals) -> {
            if (!vals.isEmpty()) {
                scatter.put("mood_" + bucket,
                        round2(vals.stream().mapToDouble(Double::doubleValue).average().orElse(0)));
            }
        });

        String interpretation;
        double abs = Math.abs(pearson);
        if      (abs >= 0.7) interpretation = "Strong correlation";
        else if (abs >= 0.4) interpretation = "Moderate correlation";
        else if (abs >= 0.2) interpretation = "Weak correlation";
        else                  interpretation = "No meaningful correlation";

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("data_points",              n);
        m.put("pearson_r",                round2(pearson));
        m.put("r_squared",                round2(pearson * pearson));
        m.put("interpretation",           interpretation);
        m.put("avg_mood_vs_avg_sentiment", scatter);
        m.put("note",
                "Pearson r between user self-reported mood (1=Struggling, 9=Great) " +
                "and AI-detected sentiment (-1=Negative, +1=Positive). " +
                "r² shows what proportion of mood variance is explained by the AI signal. " +
                "This cross-validation of subjective vs objective measurement is a " +
                "novel contribution of the TheraReflect architecture.");
        return m;
    }

    // ================================================================== //
    //  5. Temporal Trends
    //     Weekly journal volume, avg sentiment, avg mood over last 8 weeks
    // ================================================================== //

    private Map<String, Object> buildTemporalTrends() {
        LocalDateTime since = LocalDateTime.now().minusWeeks(8);

        List<Object[]> volumeRows    = journalRepository.countByWeek(since);
        List<Object[]> sentimentRows = journalRepository.avgSentimentByWeek(since);
        List<Object[]> moodRows      = journalRepository.avgMoodByWeek(since);

        // Index by week string
        Map<String, Long>   volume    = new LinkedHashMap<>();
        Map<String, Double> sentiment = new LinkedHashMap<>();
        Map<String, Double> mood      = new LinkedHashMap<>();

        for (Object[] r : volumeRows)    volume.put((String) r[0],    ((Number) r[1]).longValue());
        for (Object[] r : sentimentRows) sentiment.put((String) r[0], round2(((Number) r[1]).doubleValue()));
        for (Object[] r : moodRows)      mood.put((String) r[0],      round2(((Number) r[1]).doubleValue()));

        // Merge into weekly timeline
        Set<String> allWeeks = new TreeSet<>();
        allWeeks.addAll(volume.keySet());
        allWeeks.addAll(sentiment.keySet());
        allWeeks.addAll(mood.keySet());

        List<Map<String, Object>> timeline = new ArrayList<>();
        for (String week : allWeeks) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("week",              week);
            entry.put("journal_count",     volume.getOrDefault(week, 0L));
            entry.put("avg_ai_sentiment",  sentiment.getOrDefault(week, null));
            entry.put("avg_mood_score",    mood.getOrDefault(week, null));
            timeline.add(entry);
        }

        // Trend direction: compare first half vs second half avg sentiment
        String sentimentTrend = "insufficient data";
        if (timeline.size() >= 4) {
            int half = timeline.size() / 2;
            double firstHalf = timeline.subList(0, half).stream()
                    .filter(e -> e.get("avg_ai_sentiment") != null)
                    .mapToDouble(e -> (Double) e.get("avg_ai_sentiment")).average().orElse(0);
            double secondHalf = timeline.subList(half, timeline.size()).stream()
                    .filter(e -> e.get("avg_ai_sentiment") != null)
                    .mapToDouble(e -> (Double) e.get("avg_ai_sentiment")).average().orElse(0);
            sentimentTrend = secondHalf > firstHalf + 0.05 ? "improving"
                           : secondHalf < firstHalf - 0.05 ? "worsening"
                           : "stable";
        }

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("period",            "Last 8 weeks");
        m.put("weekly_timeline",   timeline);
        m.put("sentiment_trend",   sentimentTrend);
        m.put("note",
                "Weekly aggregates of journal activity, AI sentiment, and self-reported mood. " +
                "Trend direction compares the first 4 weeks vs last 4 weeks of the period.");
        return m;
    }

    // ================================================================== //
    //  6. Clinical Mapping Coverage & Agreement
    //     Checks how often the AI's detected sentiment direction
    //     agrees with the known clinical polarity of the mapped category.
    // ================================================================== //

    private Map<String, Object> buildMappingAccuracy() {
        List<Object[]> rows = journalRepository.findDiagnosisWithScores();

        // Expected sentiment polarity per clinical category
        Map<String, String> expectedPolarity = Map.of(
                "Depression",         "negative",
                "Anxiety",            "negative",
                "Stress",             "negative",
                "Addiction",          "negative",
                "Cognitive Distress", "negative",
                "Positive",           "positive",
                "General Observation","neutral"
        );

        int total = 0, consistent = 0;
        Map<String, int[]> categoryStats = new LinkedHashMap<>(); // [consistent, total]

        for (Object[] row : rows) {
            String breakdown     = (String) row[0];
            Double sentimentScore = (Double) row[1];
            if (breakdown == null || sentimentScore == null) continue;

            String category = extractPrimaryCategory(breakdown);
            String expected = expectedPolarity.getOrDefault(category, "neutral");

            String actual = sentimentScore > 0.1  ? "positive"
                          : sentimentScore < -0.1 ? "negative"
                          : "neutral";

            boolean match = expected.equals(actual) ||
                            (expected.equals("neutral") && Math.abs(sentimentScore) <= 0.3);

            categoryStats.computeIfAbsent(category, k -> new int[]{0, 0});
            categoryStats.get(category)[1]++;
            total++;
            if (match) {
                categoryStats.get(category)[0]++;
                consistent++;
            }
        }

        double overallConsistency = total > 0
                ? round2(consistent * 100.0 / total)
                : 0;

        // Per-category consistency
        Map<String, Object> perCategory = new LinkedHashMap<>();
        categoryStats.forEach((cat, stats) -> {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("consistent",        stats[0]);
            entry.put("total",             stats[1]);
            entry.put("consistency_pct",   stats[1] > 0 ? round2(stats[0] * 100.0 / stats[1]) : 0);
            perCategory.put(cat, entry);
        });

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("entries_evaluated",             total);
        m.put("overall_consistency_pct",       overallConsistency);
        m.put("per_category_consistency",      perCategory);
        m.put("what_this_measures",
                "Checks whether the AI's sentiment score direction (positive/negative/neutral) " +
                "is consistent with the clinical polarity of the mapped category. " +
                "e.g. if a journal is mapped to 'Depression', the sentiment score should be negative. " +
                "This validates that the 28→7 clinical mapping layer is internally coherent " +
                "and is a novel evaluation metric introduced by TheraReflect.");
        return m;
    }

    // ================================================================== //
    //  Helpers
    // ================================================================== //

    private String extractPrimaryCategory(String breakdown) {
        if (breakdown == null || breakdown.isBlank()) return "General Observation";
        String first = breakdown.split(",")[0].trim();
        for (String cat : List.of("Depression","Anxiety","Stress","Positive",
                                   "Cognitive Distress","Addiction","General Observation")) {
            if (first.contains(cat)) return cat;
        }
        // Fallback: scan full string
        for (String cat : List.of("Depression","Anxiety","Stress","Positive",
                                   "Cognitive Distress","Addiction")) {
            if (breakdown.contains(cat)) return cat;
        }
        return "General Observation";
    }

    private double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
