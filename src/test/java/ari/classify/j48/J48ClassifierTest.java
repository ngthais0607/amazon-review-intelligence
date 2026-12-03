package ari.classify.j48;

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
import weka.classifiers.trees.J48;
import weka.core.Instances;
import weka.core.SerializationHelper;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class J48ClassifierTest {

    @TempDir
    Path temporary;

    @Test
    void serviceTrainsAndReloadsIdenticalPredictionsOnTheFixture() throws Exception {
        AppConfig config = new AppConfig();
        config.j48.confidenceFactor = 0.4;
        config.j48.minNumObj = 10;
        ReviewClassifier classifier = new J48Classifier();
        assertEquals(ModelKind.J48, classifier.kind());
        classifier.configure(config);
        classifier.train(ArffData.load(Paths.get("fixtures/train.arff")));
        Instances test = ArffData.load(Paths.get("fixtures/test.arff"));
        List<Prediction> before = classifier.predict(test);

        Path model = temporary.resolve(ModelKind.J48.fileName);
        classifier.save(model);
        classifier.save(model);
        FilteredClassifier stored = assertInstanceOf(FilteredClassifier.class, SerializationHelper.read(model.toString()));
        J48 tree = assertInstanceOf(J48.class, stored.getClassifier());
        assertEquals(0.4f, tree.getConfidenceFactor());
        assertEquals(10, tree.getMinNumObj());

        J48Classifier loaded = new J48Classifier();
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
    void rejectsAnArtifactThatDoesNotContainJ48() throws Exception {
        Path wrongModel = temporary.resolve("wrong-model");
        SerializationHelper.write(wrongModel.toString(), new ZeroR());

        J48Classifier classifier = new J48Classifier();
        assertThrows(AppException.class, () -> classifier.load(wrongModel));
    }
}
