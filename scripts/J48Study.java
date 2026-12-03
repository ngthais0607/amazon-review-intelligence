import ari.config.AppConfig;
import ari.core.EvalResult;
import ari.core.ModelKind;
import ari.core.Modules;
import ari.io.ArffData;
import ari.io.ResultFiles;
import weka.core.Instances;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Chạy các thí nghiệm của C trên train qua Evaluator của nhóm. */
public class J48Study {
    private static final double[] CONFIDENCES = {0.10, 0.25, 0.40};
    private static final int[] MIN_LEAF_SIZES = {2, 10, 50};

    public static void main(String[] args) throws Exception {
        if (args.length != 4) {
            throw new IllegalArgumentException("Usage: J48Study.java train.arff train-without-3-stars.arff out workers");
        }
        Path train = Path.of(args[0]);
        Path withoutThreeStars = Path.of(args[1]);
        Path out = Path.of(args[2]);
        int workers = Integer.parseInt(args[3]);
        if (workers < 1) {
            throw new IllegalArgumentException("workers must be positive");
        }
        Files.createDirectory(out);

        ExecutorService pool = Executors.newFixedThreadPool(workers);
        try {
            AppConfig defaults = new AppConfig();
            Future<EvalResult> baseline = pool.submit(
                    () -> evaluate("EXP-02", train, defaults, false, defaults.evaluation.folds));
            List<AppConfig> grid = new ArrayList<>();
            List<Callable<EvalResult>> jobs = new ArrayList<>();
            for (double confidence : CONFIDENCES) {
                for (int minLeafSize : MIN_LEAF_SIZES) {
                    AppConfig candidate = new AppConfig();
                    candidate.j48.confidenceFactor = confidence;
                    candidate.j48.minNumObj = minLeafSize;
                    grid.add(candidate);
                    String id = String.format(Locale.ROOT, "EXP-03-c%.2f-m%d", confidence, minLeafSize);
                    jobs.add(() -> evaluate(id, train, candidate, false, defaults.evaluation.tuningFolds));
                }
            }
            List<EvalResult> tuning = new ArrayList<>();
            for (Future<EvalResult> job : pool.invokeAll(jobs)) {
                tuning.add(job.get());
            }
            ResultFiles.appendMetrics(out.resolve("tuning.csv"), tuning);
            AppConfig selected = grid.get(bestIndex(tuning));
            System.out.printf(Locale.ROOT, "Selected c=%.2f m=%d%n",
                    selected.j48.confidenceFactor, selected.j48.minNumObj);

            AppConfig balanced = new AppConfig();
            balanced.j48.confidenceFactor = selected.j48.confidenceFactor;
            balanced.j48.minNumObj = selected.j48.minNumObj;
            balanced.filter.classBalancer = true;
            int folds = selected.evaluation.folds;
            List<Callable<EvalResult>> variants = List.of(
                    () -> evaluate("EXP-06-text-only", train, selected, true, folds),
                    () -> evaluate("EXP-06-balanced", train, balanced, false, folds),
                    () -> evaluate("EXP-06-without-3-stars", withoutThreeStars, selected, false, folds));
            List<Future<EvalResult>> ablations = new ArrayList<>();
            for (Callable<EvalResult> variant : variants) {
                ablations.add(pool.submit(variant));
            }
            List<EvalResult> results = new ArrayList<>();
            EvalResult baselineResult = baseline.get();
            results.add(baselineResult);
            if (selected.j48.confidenceFactor != defaults.j48.confidenceFactor
                    || selected.j48.minNumObj != defaults.j48.minNumObj) {
                results.add(evaluate("EXP-03-selected", train, selected, false, folds));
            }
            ResultFiles.appendMetrics(out.resolve("cv.csv"), results);
            for (Future<EvalResult> job : ablations) {
                ResultFiles.appendMetrics(out.resolve("cv.csv"), List.of(job.get()));
            }
        } finally {
            pool.shutdownNow();
        }
    }

    private static int bestIndex(List<EvalResult> tuning) {
        int best = 0;
        for (int i = 1; i < tuning.size(); i++) {
            if (macroF1(tuning.get(i)) > macroF1(tuning.get(best))) {
                best = i;
            }
        }
        return best;
    }

    private static double macroF1(EvalResult result) {
        return result.metrics.get(EvalResult.MACRO_F1);
    }

    private static EvalResult evaluate(String id, Path file, AppConfig config, boolean textOnly, int folds)
            throws Exception {
        Instances data = ArffData.load(file);
        if (textOnly) {
            data.deleteAttributeAt(data.attribute(ArffData.LENGTH).index());
            data.deleteAttributeAt(data.attribute(ArffData.VERIFIED).index());
        }
        EvalResult result = Modules.evaluator(config)
                .crossValidate(Modules.classifier(ModelKind.J48, config), data, folds, config.seed);
        result.experimentId = id;
        System.out.printf(Locale.ROOT, "%s rows=%d folds=%d macro_f1=%.6f accuracy=%.6f%n", id,
                data.numInstances(), folds, macroF1(result), result.metrics.get(EvalResult.ACCURACY));
        return result;
    }
}
