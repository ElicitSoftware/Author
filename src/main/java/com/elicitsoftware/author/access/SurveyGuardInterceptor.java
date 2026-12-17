package com.elicitsoftware.author.access;

/*-
 * ***LICENSE_START***
 * Elicit Author
 * %%
 * Copyright (C) 2025 - 2026 Elicit Software LLC
 * %%
 * PolyForm Noncommercial License 1.0.0
 * <https://polyformproject.org/licenses/noncommercial/1.0.0>
 * ***LICENSE_END***
 */

import com.elicitsoftware.author.AuthoringException;
import com.elicitsoftware.author.i18n.Translations;
import com.elicitsoftware.model.StructuralElement;
import com.elicitsoftware.model.Survey;
import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.interceptor.AroundInvoke;
import jakarta.interceptor.Interceptor;
import jakarta.interceptor.InvocationContext;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lets a call to a {@link SurveyGuarded} bean through only for an author granted on the survey
 * the call names (UC-053 BR-003). It runs before the transaction interceptor, so a refused call
 * opens none.
 */
@SurveyGuarded
@Interceptor
@Priority(Interceptor.Priority.PLATFORM_BEFORE + 100)
public class SurveyGuardInterceptor {

    /** How a method names its survey. */
    public enum Source {
        /** The method carries {@link NotSurveyBound}. */
        NONE,
        /** A parameter carries {@link SurveyId}. */
        ID,
        /** A parameter is the survey itself. */
        SURVEY,
        /** A parameter is one of the survey's elements. */
        ELEMENT
    }

    /**
     * Where a method's survey is found.
     *
     * @param source the kind of parameter
     * @param index  its position; -1 for {@link Source#NONE}
     */
    public record Binding(Source source, int index) {
    }

    private static final Map<Method, Binding> BINDINGS = new ConcurrentHashMap<>();

    @Inject
    SurveyAccess access;

    /**
     * Works out how a method names its survey: the opt-out first, then a {@link SurveyId}
     * parameter, then the first parameter that is a survey, then the first that is one of its
     * elements.
     *
     * @param method the method
     * @return the binding, or {@code null} when the method names no survey and has not opted out
     */
    public static Binding bindingOf(Method method) {
        if (method.isAnnotationPresent(NotSurveyBound.class)) {
            return new Binding(Source.NONE, -1);
        }
        Class<?>[] types = method.getParameterTypes();
        Annotation[][] annotations = method.getParameterAnnotations();
        for (int i = 0; i < types.length; i++) {
            for (Annotation annotation : annotations[i]) {
                if (annotation instanceof SurveyId && (types[i] == int.class || types[i] == Integer.class)) {
                    return new Binding(Source.ID, i);
                }
            }
        }
        for (int i = 0; i < types.length; i++) {
            if (Survey.class.isAssignableFrom(types[i])) {
                return new Binding(Source.SURVEY, i);
            }
        }
        for (int i = 0; i < types.length; i++) {
            if (StructuralElement.class.isAssignableFrom(types[i])) {
                return new Binding(Source.ELEMENT, i);
            }
        }
        return null;
    }

    @AroundInvoke
    Object guard(InvocationContext context) throws Exception {
        Method method = context.getMethod();
        Binding binding = BINDINGS.computeIfAbsent(method, m -> {
            Binding found = bindingOf(m);
            // A sentinel is not needed: a method with no binding fails on every call, below.
            return found == null ? new Binding(null, -1) : found;
        });
        if (binding.source() == null) {
            // UC-053 BR-004: a method that says nothing about its survey is refused.
            throw new IllegalStateException(method.getDeclaringClass().getSimpleName() + "." + method.getName()
                    + " names no survey: annotate a parameter with @SurveyId or the method with @NotSurveyBound");
        }
        if (binding.source() == Source.NONE) {
            if (!access.isAuthor()) {
                throw new AuthoringException(Translations.get("error.access.notAuthor"));
            }
            return context.proceed();
        }
        Object argument = context.getParameters()[binding.index()];
        Integer surveyId = switch (binding.source()) {
            case ID -> (Integer) argument;
            case SURVEY -> argument == null ? null : ((Survey) argument).id;
            case ELEMENT -> argument == null ? null : ((StructuralElement) argument).surveyId;
            default -> null;
        };
        if (surveyId == null) {
            throw new AuthoringException(Translations.get("error.survey.notFound"));
        }
        access.require(surveyId);
        return context.proceed();
    }
}
