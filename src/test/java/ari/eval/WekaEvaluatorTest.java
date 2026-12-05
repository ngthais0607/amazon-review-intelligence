package ari.eval;

import ari.classify.rf.RandomForestClassifier;
import ari.config.AppConfig;
import ari.core.EvalResult;
import ari.core.ModelKind;
import ari.io.ArffData;
import org.junit.jupiter.api.Test;
import weka.core.Instances;

import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.*;

class WekaEvaluatorTest {

    @Test
    void crossValidateAndHoldoutProduceValidMetrics() throws Exception {
        Instances train = ArffData.load(Paths.get("fixtures/train.arff"));
        Instances test = ArffData.load(Paths.get("fixtures/test.arff"));

        AppConfig cfg = new AppConfig();
        cfg.rf.numIterations = 10;

        RandomForestClassifier rf = new RandomForestClassifier();
        rf.configure(cfg);

        WekaEvaluator evaluator = new WekaEvaluator();
        evaluator.configure(cfg);

        EvalResult cv = evaluator.crossValidate(rf, train, 3, 42L);
        assertEquals(ModelKind.RANDOM_FOREST, cv.model);
        assertEquals("cv", cv.split);
        assertEquals(3, cv.folds);
        assertTrue(cv.metrics.get(EvalResult.MACRO_F1) >= 0.0 && cv.metrics.get(EvalResult.MACRO_F1) <= 1.0);
        assertTrue(cv.metrics.get(EvalResult.ROC_AUC) >= 0.0 && cv.metrics.get(EvalResult.ROC_AUC) <= 1.0);

        rf.train(train);
        EvalResult holdout = evaluator.holdout(rf, test);
        assertEquals("holdout", holdout.split);
        assertEquals(test.numInstances(), holdout.predictions.size());
        assertNotNull(holdout.confusion);
        assertEquals(2, holdout.confusion.length);
    }
}