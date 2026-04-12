package com.example.mentalhealth.repository;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import com.example.mentalhealth.entity.Journal;
import com.example.mentalhealth.entity.Patient;

@Repository
public interface JournalRepository extends JpaRepository<Journal, Long> {

    List<Journal> findByPatientOrderByCreatedAtDesc(Patient patient);
    List<Journal> findByPatient(Patient patient);
    List<Journal> findByPatientAndDetectedIssuesContaining(Patient patient, String issue);

    // ── Metrics queries ────────────────────────────────────────────────

    // Total journals analysed (has AI output)
    @Query("SELECT COUNT(j) FROM Journal j WHERE j.aiAnalysis IS NOT NULL AND j.aiAnalysis <> ''")
    long countAnalysed();

    // Total journals ever saved
    @Query("SELECT COUNT(j) FROM Journal j")
    long countTotal();

    // Average sentiment score across all entries
    @Query("SELECT AVG(j.sentimentScore) FROM Journal j WHERE j.sentimentScore IS NOT NULL")
    Double avgSentimentScore();

    // Average mood score (self-reported)
    @Query("SELECT AVG(j.moodScore) FROM Journal j WHERE j.moodScore IS NOT NULL")
    Double avgMoodScore();

    // Journals grouped by week for trend (last 8 weeks)
    @Query("SELECT FUNCTION('DATE_FORMAT', j.createdAt, '%Y-%u') as week, COUNT(j) " +
           "FROM Journal j WHERE j.createdAt >= :since GROUP BY week ORDER BY week ASC")
    List<Object[]> countByWeek(@Param("since") LocalDateTime since);

    // Sentiment score over time (weekly avg, last 8 weeks)
    @Query("SELECT FUNCTION('DATE_FORMAT', j.createdAt, '%Y-%u') as week, AVG(j.sentimentScore) " +
           "FROM Journal j WHERE j.sentimentScore IS NOT NULL AND j.createdAt >= :since " +
           "GROUP BY week ORDER BY week ASC")
    List<Object[]> avgSentimentByWeek(@Param("since") LocalDateTime since);

    // Mood score over time (weekly avg)
    @Query("SELECT FUNCTION('DATE_FORMAT', j.createdAt, '%Y-%u') as week, AVG(j.moodScore) " +
           "FROM Journal j WHERE j.moodScore IS NOT NULL AND j.createdAt >= :since " +
           "GROUP BY week ORDER BY week ASC")
    List<Object[]> avgMoodByWeek(@Param("since") LocalDateTime since);

    // All journals that have both moodScore and sentimentScore (for correlation)
    @Query("SELECT j FROM Journal j WHERE j.moodScore IS NOT NULL AND j.sentimentScore IS NOT NULL")
    List<Journal> findWithBothScores();

    // Entries with detectedIssues for distribution analysis
    @Query("SELECT j.detectedIssues FROM Journal j WHERE j.detectedIssues IS NOT NULL AND j.detectedIssues <> ''")
    List<String> findAllDetectedIssues();

    // Confidence proxy: entries where top diagnosis confidence > threshold
    // We store breakdown like "Sadness → Depression (82%)" so we parse on the app side
    @Query("SELECT j.detectedIssues, j.sentimentScore, j.moodScore FROM Journal j " +
           "WHERE j.detectedIssues IS NOT NULL ORDER BY j.createdAt DESC")
    List<Object[]> findDiagnosisWithScores();

    // Count distinct patients who have journalled
    @Query("SELECT COUNT(DISTINCT j.patient) FROM Journal j")
    long countActivePatients();
}
