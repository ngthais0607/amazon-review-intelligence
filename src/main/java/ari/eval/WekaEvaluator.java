package ari.eval;

import ari.config.AppConfig;
import ari.core.EvalResult;
import ari.core.Evaluator;
import ari.core.Modules;
import ari.core.Prediction;
import ari.core.ReviewClassifier;
import ari.io.ArffData;
import weka.classifiers.Evaluation;
import weka.core.Instances;

import java.util.List;
import java.util.Random;

public final class WekaEvaluator implements Evaluator {

    private AppConfig config = new AppConfig();

    @Override
    public void configure(AppConfig config) {
        this.config = config != null ? config : new AppConfig();
    }

    @Override
    public EvalResult crossValidate(ReviewClassifier classifier, Instances train, int folds, long seed) throws Exception {
        Instances data = new Instances(train);
        data.setClassIndex(data.numAttributes() - 1);
        data.randomize(new Random(seed));
        if (data.classAttribute().isNominal()) {
            data.stratify(folds);
        }

        Evaluation eval = new Evaluation(data);
        long totalTrainMs = 0L;
        long totalPredictMs = 0L;

        for (int fold = 0; fold < folds; fold++) {
            Instances foldTrain = data.trainCV(folds, fold, new Random(seed));
            Instances foldTest = data.testCV(folds, fold);

            ReviewClassifier foldModel = Modules.classifier(classifier.kind(), config);
            long t0 = System.nanoTime();
            foldModel.train(foldTrain);
            totalTrainMs += (System.nanoTime() - t0) / 1_000_000L;

            long t1 = System.nanoTime();
            List<Prediction> preds = foldModel.predict(foldTest);
            totalPredictMs += (System.nanoTime() - t1) / 1_000_000L;

            int posIdx = foldTest.classAttribute().indexOfValue(ArffData.POSITIVE);
            int nonPosIdx = foldTest.classAttribute().indexOfValue(ArffData.NON_POSITIVE);
            for (int i = 0; i < foldTest.numInstances(); i++) {
                double[] dist = new double[foldTest.numClasses()];
                double pPos = preds.get(i).probabilityPositive;
                dist[posIdx] = pPos;
                dist[nonPosIdx] = 1.0 - pPos;
                eval.evaluateModelOnceAndRecordPrediction(dist, foldTest.instance(i));
            }
        }

        EvalResult result = buildResult(eval, data);
        result.model = classifier.kind();
        result.split = "cv";
        result.folds = folds;
        result.seed = seed;
        result.metrics.put(EvalResult.TRAIN_MS, (double) totalTrainMs);
        result.metrics.put(EvalResult.PREDICT_MS, (double) totalPredictMs);
        return result;
    }

    @Override
    public EvalResult holdout(ReviewClassifier trainedClassifier, Instances test) throws Exception {
        Instances data = new Instances(test);
        data.setClassIndex(data.numAttributes() - 1);

        List<Prediction> predictions = null;
        long sumPredictMs = 0L;
        for (int run = 0; run < 3; run++) {
            long t0 = System.nanoTime();
            predictions = trainedClassifier.predict(data);
            sumPredictMs += (System.nanoTime() - t0) / 1_000_000L;
        }
        double avgPredictMs = sumPredictMs / 3.0;

        Evaluation eval = new Evaluation(data);
        int posIdx = data.classAttribute().indexOfValue(ArffData.POSITIVE);
        int nonPosIdx = data.classAttribute().indexOfValue(ArffData.NON_POSITIVE);

        for (int i = 0; i < data.numInstances(); i++) {
            Prediction p = predictions.get(i);
            double[] dist = new double[data.numClasses()];
            dist[posIdx] = p.probabilityPositive;
            dist[nonPosIdx] = 1.0 - p.probabilityPositive;
            eval.evaluateModelOnceAndRecordPrediction(dist, data.instance(i));
        }

        EvalResult result = buildResult(eval, data);
        result.model = trainedClassifier.kind();
        result.split = "holdout";
        result.folds = 0;
        result.seed = config.seed;
        result.metrics.put(EvalResult.PREDICT_MS, avgPredictMs);
        result.predictions.addAll(predictions);
        return result;
    }

    private EvalResult buildResult(Evaluation eval, Instances data) {
        EvalResult res = new EvalResult();
        int posIdx = data.classAttribute().indexOfValue(ArffData.POSITIVE);
        int nonPosIdx = data.classAttribute().indexOfValue(ArffData.NON_POSITIVE);

        double pPos = safe(eval.precision(posIdx));
        double rPos = safe(eval.recall(posIdx));
        double f1Pos = safe(eval.fMeasure(posIdx));

        double pNon = safe(eval.precision(nonPosIdx));
        double rNon = safe(eval.recall(nonPosIdx));
        double f1Non = safe(eval.fMeasure(nonPosIdx));

        double macroF1 = (f1Pos + f1Non) / 2.0;

        res.metrics.put(EvalResult.MACRO_F1, macroF1);
        res.metrics.put(EvalResult.ACCURACY, safe(eval.pctCorrect() / 100.0));
        res.metrics.put(EvalResult.WEIGHTED_F1, safe(eval.weightedFMeasure()));
        res.metrics.put(EvalResult.KAPPA, safe(eval.kappa()));
        res.metrics.put(EvalResult.ROC_AUC, safe(eval.areaUnderROC(posIdx)));

        res.metrics.put(EvalResult.perClass("precision", ArffData.POSITIVE), pPos);
        res.metrics.put(EvalResult.perClass("recall", ArffData.POSITIVE), rPos);
        res.metrics.put(EvalResult.perClass("f1", ArffData.POSITIVE), f1Pos);

        res.metrics.put(EvalResult.perClass("precision", ArffData.NON_POSITIVE), pNon);
        res.metrics.put(EvalResult.perClass("recall", ArffData.NON_POSITIVE), rNon);
        res.metrics.put(EvalResult.perClass("f1", ArffData.NON_POSITIVE), f1Non);

        double[][] rawCm = eval.confusionMatrix();
        res.confusion = new int[][]{
                {(int) Math.round(rawCm[posIdx][posIdx]), (int) Math.round(rawCm[posIdx][nonPosIdx])},
                {(int) Math.round(rawCm[nonPosIdx][posIdx]), (int) Math.round(rawCm[nonPosIdx][nonPosIdx])}
        };
        return res;
    }

    private static double safe(double val) {
        return Double.isNaN(val) ? 0.0 : val;
    }
}