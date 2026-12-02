package ari.classify.j48;

import ari.AppException;
import ari.config.AppConfig;
import ari.core.ModelKind;
import ari.core.Modules;
import ari.core.Prediction;
import ari.core.ReviewClassifier;
import ari.io.ArffData;
import weka.classifiers.meta.FilteredClassifier;
import weka.classifiers.trees.J48;
import weka.core.Instance;
import weka.core.Instances;
import weka.core.SerializationHelper;
import weka.core.Utils;

import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/** J48 cho sentiment, lưu cả cây và pipeline đã fit trong cùng một model. */
public final class J48Classifier implements ReviewClassifier {

    private AppConfig config;
    private FilteredClassifier model;

    @Override
    public ModelKind kind() {
        return ModelKind.J48;
    }

    @Override
    public void configure(AppConfig config) {
        this.config = config;
    }

    @Override
    public void train(Instances train) throws Exception {
        J48 tree = new J48();
        tree.setConfidenceFactor((float) config.j48.confidenceFactor);
        tree.setMinNumObj(config.j48.minNumObj);

        FilteredClassifier trained = (FilteredClassifier) Modules.pipelineFactory().build(tree, config);
        trained.buildClassifier(train);
        model = trained;
    }

    @Override
    public List<Prediction> predict(Instances data) throws Exception {
        FilteredClassifier trained = trainedModel();
        String headerError = trained.getFilter().getCopyOfInputFormat().equalHeadersMsg(data);
        if (headerError != null) {
            throw AppException.badInput("Prediction data header does not match DECISIONTREE: " + headerError);
        }

        int positiveIndex = data.classAttribute().indexOfValue(ArffData.POSITIVE);
        List<Prediction> predictions = new ArrayList<>(data.numInstances());
        for (int index = 0; index < data.numInstances(); index++) {
            Instance row = data.instance(index);
            String actual = row.classIsMissing() ? null : row.stringValue(data.classIndex());
            Instance unlabeled = (Instance) row.copy();
            unlabeled.setClassMissing();

            double[] distribution = trained.distributionForInstance(unlabeled);
            String predicted = data.classAttribute().value(Utils.maxIndex(distribution));
            predictions.add(new Prediction(index, actual, predicted, distribution[positiveIndex]));
        }
        return predictions;
    }

    @Override
    public void save(Path file) throws Exception {
        FilteredClassifier trained = trainedModel();
        Path target = file.toAbsolutePath();
        Path temporary = Files.createTempFile(target.getParent(), "j48-", ".tmp");
        try {
            SerializationHelper.write(temporary.toString(), trained);
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    @Override
    public void load(Path file) throws Exception {
        Object stored = SerializationHelper.read(file.toString());
        if (!(stored instanceof FilteredClassifier) || !(((FilteredClassifier) stored).getClassifier() instanceof J48)) {
            throw AppException.badInput(file + ": expected a FilteredClassifier containing J48");
        }
        model = (FilteredClassifier) stored;
    }

    private FilteredClassifier trainedModel() {
        if (model == null) {
            throw AppException.runtime("DECISIONTREE must be trained or loaded first", null);
        }
        return model;
    }
}
