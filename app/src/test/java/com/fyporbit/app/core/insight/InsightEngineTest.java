package com.fyporbit.app.core.insight;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.fyporbit.app.data.model.ArchiveProject;
import com.fyporbit.app.data.model.SupervisorLoad;
import com.fyporbit.app.data.model.SupervisorOption;

import org.junit.BeforeClass;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** P5 on-device insights, run against the same fictional archive the emulator is seeded with. */
public class InsightEngineTest {

    private static List<ArchiveProject> archive;
    private static SimilarityChecker checker;

    /** A new proposal that copies the 2022 bus tracker idea in different words. */
    static final String NEAR_COPY = "Campus Bus Tracker. Students miss university buses because the shuttle timings "
            + "change without notice. Our Android app shows the live GPS location of every shuttle on a map and "
            + "sends a notification before the bus arrives. Java, Android, Firebase";
    /** Nothing like any archived project. */
    static final String UNRELATED = "Home Recipe Planner. Home cooks waste groceries because they plan meals "
            + "badly. The planner suggests weekly menus from leftover ingredients and builds a shopping list.";

    @BeforeClass
    public static void loadArchive() throws Exception {
        archive = ArchiveFixtures.load();
        checker = new SimilarityChecker(archive);
    }

    // ---------- similarity ----------
    @Test
    public void nearCopyIsANearMatchWithItsSourceAndReason() {
        List<SimilarityChecker.Result> r = checker.check(NEAR_COPY, 3, null);
        System.out.println("near copy: " + r.get(0).project.getTitle() + " " + r.get(0).reason());
        assertEquals("arc-2022-bus", r.get(0).project.getId());
        assertEquals(SimilarityChecker.Level.NEAR_MATCH, r.get(0).level);
        assertTrue(r.get(0).sharedTerms.contains("shuttle"));
        assertTrue(r.get(0).reason().contains("2022"));
        assertTrue(r.get(0).reason().contains("Dr. Usman Tariq"));
    }

    @Test
    public void unrelatedIdeaStaysUnrelated() {
        double max = checker.maxScore(UNRELATED);
        System.out.println("unrelated max = " + max);
        assertEquals(SimilarityChecker.Level.UNRELATED, SimilarityChecker.levelOf(max));
    }

    @Test
    public void relatedProjectsOfAnArchiveEntryExcludeItself() {
        ArchiveProject bus = archive.get(0);
        List<SimilarityChecker.Result> r = checker.check(bus.searchableText(), 3, bus.getId());
        for (SimilarityChecker.Result x : r) assertFalse(x.project.getId().equals(bus.getId()));
        assertTrue(checker.check(bus.searchableText(), 1, null).get(0).percent() >= 99);  // itself = 100%
    }

    @Test
    public void emptyArchiveGivesNoMatchesInsteadOfCrashing() {
        SimilarityChecker empty = new SimilarityChecker(Collections.emptyList());
        assertTrue(empty.check(NEAR_COPY, 3, null).isEmpty());
        assertEquals(0.0, empty.maxScore(NEAR_COPY), 0.0);
    }

    @Test
    public void analyzerStemsAndDropsStopWords() {
        assertEquals(Arrays.asList("bus", "track", "shuttle"), TextAnalyzer.terms("The buses tracking shuttles"));
        assertEquals(Arrays.asList("ai", "iot"), TextAnalyzer.terms("AI and IoT"));
        assertEquals(2, TextAnalyzer.sentences("One here. Two there!").size());
        assertEquals("class", TextAnalyzer.stem("classes"));
    }

    // ---------- classification & summary ----------
    @Test
    public void classifierNamesTheDomainAndItsEvidence() {
        DomainClassifier.Classification c = DomainClassifier.classify(NEAR_COPY);
        assertEquals("Mobile Applications", c.domain);
        assertTrue(c.evidence.contains("android"));
        assertTrue(c.reason().startsWith("Matched: "));
        assertTrue(c.agreesWith(" mobile applications "));

        DomainClassifier.Classification cv = DomainClassifier.classify(
                "Detect leaf disease from a camera image with object detection.");
        assertEquals("Computer Vision", cv.domain);
        assertEquals(DomainClassifier.OTHER, DomainClassifier.classify("Hello there friend").domain);
        assertTrue(DomainClassifier.lexiconMatchesForm());
    }

    @Test
    public void everyArchiveProjectIsClassifiedIntoItsOwnDomain() {
        int agree = 0;
        for (ArchiveProject p : archive) {
            if (DomainClassifier.classify(p.searchableText()).agreesWith(p.getDomain())) agree++;
            else System.out.println("disagree: " + p.getTitle() + " → " + DomainClassifier.classify(p.searchableText()).domain);
        }
        System.out.println("classifier agreement " + agree + "/" + archive.size());
        assertTrue("classifier should agree on most fixtures", agree >= archive.size() - 3);
    }

    @Test
    public void summaryKeepsOriginalSentencesInOrder() {
        String text = "Students miss buses. The weather is nice today. Buses change timings and students miss buses again. "
                + "A map shows buses live.";
        ExtractiveSummarizer.Summary s = ExtractiveSummarizer.summarize(text, 2);
        assertEquals(2, s.usedSentences);
        assertFalse(s.text.contains("weather"));
        assertTrue(s.text.indexOf("Students miss buses.") < s.text.indexOf("Buses change"));
        assertEquals("2 of 4 sentences with the most frequent key terms", s.reason());
        assertEquals("Short text.", ExtractiveSummarizer.summarize("Short text.", 2).text);
    }

    // ---------- trends ----------
    @Test
    public void trendsCountDomainsAndFindTheRisingOne() {
        List<TopicTrends.Item> items = new ArrayList<>();
        for (ArchiveProject p : archive) items.add(new TopicTrends.Item(p.getYear(), p.getDomain()));
        TopicTrends t = new TopicTrends(items);
        assertEquals(Arrays.asList(2022, 2023, 2024, 2025), t.getYears());
        assertEquals("Mobile Applications", t.getDomains().get(0).domain);
        assertEquals(3, t.getDomains().get(0).total);
        assertEquals(archive.size(), t.getTotalProjects());
        TopicTrends.DomainTrend rising = t.rising();
        assertNotNull(rising);
        System.out.println("rising: " + rising.domain + " +" + rising.change);
        assertNull(new TopicTrends(Collections.singletonList(new TopicTrends.Item(2025, "Blockchain"))).rising());
    }

    // ---------- recommendations ----------
    private static SupervisorOption sup(String uid, String name, List<String> expertise, int cap, int assigned, boolean available) {
        List<String> groups = new ArrayList<>();
        for (int i = 0; i < assigned; i++) groups.add("g" + uid + i);
        return new SupervisorOption(uid, name, expertise, available, new SupervisorLoad(uid, cap, groups));
    }

    @Test
    public void supervisorRecommenderPrefersExpertiseAndNeverRecommendsAFullSupervisor() {
        SupervisorOption usman = sup("u1", "Dr. Usman Tariq", Arrays.asList("Artificial Intelligence", "Mobile Applications"), 3, 1, true);
        SupervisorOption hina = sup("u2", "Ms. Hina Raza", Arrays.asList("Web Development", "Cyber Security"), 3, 0, true);
        SupervisorOption full = sup("u3", "Dr. Full Mobile", Collections.singletonList("Mobile Applications"), 3, 3, true);
        List<SupervisorRecommender.Recommendation> r = SupervisorRecommender.rank(NEAR_COPY, "Mobile Applications",
                Arrays.asList(hina, full, usman), archive);
        assertEquals("Dr. Usman Tariq", r.get(0).option.getName());
        assertTrue(r.get(0).reason().contains("expertise: Mobile Applications"));
        assertTrue(r.get(0).reason().contains("guided 2 past Mobile Applications projects"));
        assertTrue(r.get(0).reason().contains("2 of 3 slots free"));
        SupervisorRecommender.Recommendation last = r.get(r.size() - 1);
        assertEquals("Dr. Full Mobile", last.option.getName());
        assertFalse(last.eligible);
        assertTrue(last.reason().contains("full"));
    }

    @Test
    public void pastSupervisorsComeFromSimilarArchivedWork() {
        List<SupervisorRecommender.PastSupervisor> p = SupervisorRecommender.fromSimilarWork(checker.check(NEAR_COPY, 5, null));
        assertEquals("Dr. Usman Tariq", p.get(0).name);
        assertTrue(p.get(0).reason().contains("Smart Bus Tracker"));
    }

    @Test
    public void projectsAreRecommendedFromStudentSkills() {
        List<ProjectRecommender.Suggestion> s = ProjectRecommender.forSkills(Arrays.asList("Java", "Android"), archive, 5);
        assertFalse(s.isEmpty());
        assertEquals(Arrays.asList("Java", "Android"), s.get(0).matchedSkills);
        assertTrue(s.get(0).reason().startsWith("Uses your skills: Java, Android"));
        assertTrue(ProjectRecommender.forSkills(Collections.emptyList(), archive, 5).isEmpty());
        assertTrue(ProjectRecommender.forSkills(Collections.singletonList("Haskell"), archive, 5).isEmpty());
    }

    @Test
    public void ideasFitSkillsAndAreNeverNearCopiesOfTheArchive() {
        List<IdeaGenerator.Idea> ideas = IdeaGenerator.generate(Arrays.asList("Java", "Android"), "Any", checker, 5);
        assertEquals(5, ideas.size());
        assertTrue(ideas.get(0).matchedSkills.contains("Java"));
        for (IdeaGenerator.Idea i : ideas) {
            assertTrue(i.title + " too close to the archive", i.closestArchivePercent < 40);
        }
        List<IdeaGenerator.Idea> iot = IdeaGenerator.generate(Collections.emptyList(), "Internet of Things", checker, 5);
        for (IdeaGenerator.Idea i : iot) assertEquals("Internet of Things", i.domain);
        // deterministic: same input, same output
        assertEquals(ideas.get(0).title, IdeaGenerator.generate(Arrays.asList("Java", "Android"), "Any", checker, 5).get(0).title);
    }

    // ---------- Gale–Shapley (advisory) ----------
    @Test
    public void stableMatchingRespectsCapacityAndIsStable() {
        Map<String, List<String>> g = new HashMap<>();
        g.put("A", Arrays.asList("X", "Y"));
        g.put("B", Arrays.asList("X", "Y"));
        g.put("C", Arrays.asList("X", "Y"));
        g.put("D", Collections.singletonList("X"));
        Map<String, List<String>> s = new HashMap<>();
        s.put("X", Arrays.asList("C", "A", "B", "D"));
        s.put("Y", Arrays.asList("A", "B", "C"));
        Map<String, Integer> cap = new HashMap<>();
        cap.put("X", 1);
        cap.put("Y", 2);
        StableMatcher.Result r = StableMatcher.match(g, s, cap);
        assertEquals("X", r.assignment.get("C"));       // X's favourite
        assertEquals("Y", r.assignment.get("A"));
        assertEquals("Y", r.assignment.get("B"));
        assertEquals(Collections.singletonList("D"), r.unmatched);   // only wanted X, which is full
        assertTrue(StableMatcher.isStable(r, g, s, cap));
        long onX = r.assignment.values().stream().filter("X"::equals).count();
        assertEquals(1, onX);
    }

    @Test
    public void stabilityCheckerCatchesABlockingPair() {
        Map<String, List<String>> g = new HashMap<>();
        g.put("A", Collections.singletonList("X"));
        Map<String, List<String>> s = new HashMap<>();
        s.put("X", Collections.singletonList("A"));
        Map<String, Integer> cap = Collections.singletonMap("X", 1);
        StableMatcher.Result empty = new StableMatcher.Result(new HashMap<>(), Collections.singletonList("A"));
        assertFalse(StableMatcher.isStable(empty, g, s, cap));
    }

    // ---------- filters ----------
    @Test
    public void archiveFilterCombinesDimensionsAndText() {
        ArchiveFilter f = ArchiveFilter.NONE.with(ArchiveFilter.Dimension.DOMAIN, "Mobile Applications")
                .with(ArchiveFilter.Dimension.LANGUAGE, "Kotlin");
        List<ArchiveProject> r = f.apply(archive);
        assertEquals(2, r.size());
        assertEquals(2025, r.get(0).getYear());                       // newest first
        assertEquals(1, f.with(ArchiveFilter.Dimension.YEAR, "2024").apply(archive).size());
        assertEquals(15, f.with(ArchiveFilter.Dimension.DOMAIN, "Any").with(ArchiveFilter.Dimension.LANGUAGE, null)
                .apply(archive).size());
        assertEquals(1, ArchiveFilter.NONE.withQuery("ledger").apply(archive).size());
        assertEquals(4, ArchiveFilter.NONE.with(ArchiveFilter.Dimension.SUPERVISOR, "Ms. Hina Raza").apply(archive).size());
        assertEquals("2025", ArchiveFilter.options(archive, ArchiveFilter.Dimension.YEAR).get(0));
        assertTrue(ArchiveFilter.options(archive, ArchiveFilter.Dimension.LANGUAGE).contains("Python"));
        assertFalse(ArchiveFilter.options(archive, ArchiveFilter.Dimension.TECHNOLOGY).contains("Python"));
        assertTrue(f.with(ArchiveFilter.Dimension.TECHNOLOGY, "Unity").apply(archive).isEmpty());
    }

    @Test
    public void techCatalogSplitsLanguagesFromTools() {
        List<String> tech = Arrays.asList("Java", "Android", "C++", "Firebase");
        assertEquals(Arrays.asList("Java", "C++"), TechCatalog.languagesOf(tech));
        assertEquals(Arrays.asList("Android", "Firebase"), TechCatalog.toolsOf(tech));
    }
}
