package com.waenhancer.xposed.features.media;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.lang.reflect.Method;

import org.junit.Test;

public class VerifiedEditorDurationTest {
    private static final class Spec {}

    @SuppressWarnings("unused")
    private static final class Model {
        static long A00(Spec spec, Model model, long bytes, long durationMs) { return durationMs; }
    }

    @SuppressWarnings("unused")
    private static final class Estimator {
        private long A00(Object media, Spec spec, double factor) { return 0L; }
        private Object A01(Object media, Spec spec, long bytes, boolean a, boolean b, boolean c, boolean d) { return null; }
        private Object A01(Object media, Spec spec, long bytes) { return null; }
    }

    @Test public void locatesEachMethodByItsExactShape() throws Exception {
        Method range = VerifiedEditorDuration.unique(Model.class, "A00", true, long.class,
                Spec.class, Model.class, long.class, long.class);
        assertEquals("A00", range.getName());
        Method budget = VerifiedEditorDuration.uniqueByTail(Estimator.class, "A00", long.class,
                Spec.class, double.class);
        assertEquals(3, budget.getParameterCount());
        Method scaled = VerifiedEditorDuration.uniqueByTail(Estimator.class, "A01", null,
                Spec.class, long.class, boolean.class, boolean.class, boolean.class, boolean.class);
        assertEquals(7, scaled.getParameterCount());
    }

    @Test public void aChangedShapeFailsInsteadOfHookingTheWrongMethod() {
        assertThrows(NoSuchMethodException.class, () -> VerifiedEditorDuration.unique(Model.class,
                "A00", false, long.class, Spec.class, Model.class, long.class, long.class));
        assertThrows(NoSuchMethodException.class, () -> VerifiedEditorDuration.uniqueByTail(
                Estimator.class, "A00", long.class, Spec.class, float.class));
        assertThrows(NoSuchMethodException.class, () -> VerifiedEditorDuration.uniqueByTail(
                Estimator.class, "A00", int.class, Spec.class, double.class));
    }
}
