package ari.classify.rf;

import ari.AppException;
import ari.config.AppConfig;
import ari.core.ModelKind;
import ari.core.Prediction;
import ari.core.ReviewClassifier;
import ari.io.ArffData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import weka.classifiers.meta.FilteredClassifier;
import weka.classifiers.rules.ZeroR;
import weka.classifiers.trees.RandomForest;
import weka.core.Instances;
import weka.core.SerializationHelper;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RandomForestClassifierTest {

    @TempDir
    Path temporary;

    @Test
    void serviceTrainsAndReloadsIdenticalPredictionsOnTheFixture() throws Exception {
        AppConfig config = new AppConfig();
        config.rf.numIterations = 15;
        config.rf.maxDepth = 6;
        config.rf.numExecutionSlots = 2;

        ReviewClassifier classifier = new RandomForestClassifier();
        assertEquals(ModelKind.RANDOM_FOREST, classifier.kind());
        classifier.configure(config);
        classifier.train(ArffData.load(Paths.get("fixtures/train.arff")));

        Instances test = ArffData.load(Paths.get("fixtures/test.arff"));
        List<Prediction> before = classifier.predict(test);

        Path model = temporary.resolve(ModelKind.RANDOM_FOREST.fileName);
        classifier.save(model);
        FilteredClassifier stored = assertInstanceOf(FilteredClassifier.class, SerializationHelper.read(model.toString()));
        RandomForest forest = assertInstanceOf(RandomForest.class, stored.getClassifier());
        assertEquals(15, forest.getNumIterations());
        assertEquals(6, forest.getMaxDepth());

        RandomForestClassifier loaded = new RandomForestClassifier();
        loaded.load(model);
        List<Prediction> after = loaded.predict(test);
        assertEquals(59, after.size());
        for (int index = 0; index < after.size(); index++) {
            Prediction expected = before.get(index);
            Prediction actual = after.get(index);
            assertEquals(expected.index, actual.index);
            assertEquals(expected.actual, actual.actual);
            assertEquals(expected.predicted, actual.predicted);
            assertEquals(expected.probabilityPositive, actual.probabilityPositive);
        }

        test.instance(0).setClassMissing();
        Prediction unlabeled = loaded.predict(test).get(0);
        assertNull(unlabeled.actual);
        assertEquals(before.get(0).predicted, unlabeled.predicted);
        assertEquals(before.get(0).probabilityPositive, unlabeled.probabilityPositive);

        test.renameAttribute(0, "wrong_text");
        assertThrows(AppException.class, () -> loaded.predict(test));
    }

    @Test
    void rejectsAnArtifactThatDoesNotContainRandomForest() throws Exception {
        Path wrongModel = temporary.resolve("wrong-model");
        SerializationHelper.write(wrongModel.toString(), new ZeroR());

        RandomForestClassifier classifier = new RandomForestClassifier();
        assertThrows(AppException.class, () -> classifier.load(wrongModel));
    }
}