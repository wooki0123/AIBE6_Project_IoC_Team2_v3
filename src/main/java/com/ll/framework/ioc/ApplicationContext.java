package com.ll.framework.ioc;

import com.ll.framework.ioc.annotations.Bean;
import com.ll.framework.ioc.annotations.Component;
import com.ll.framework.ioc.annotations.Configuration;
import org.reflections.Reflections;

import java.beans.Introspector;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class ApplicationContext {

    private final Map<String, Object> beanMap;
    private final Set<Class<?>> beanClasses;
    private final String basePackage;

    public ApplicationContext(String basePackage) {
        this.beanMap = new HashMap<>();
        this.beanClasses = new HashSet<>();
        this.basePackage = basePackage;

    }

    public void init() {
        Reflections reflections = new Reflections(basePackage);
        Set<Class<?>> component = reflections.getTypesAnnotatedWith(Component.class);
        Set<Class<?>> configurations = reflections.getTypesAnnotatedWith(Configuration.class);

        for(Class<?> clazz : component) {
            if(clazz.isAnnotation()) continue;
            beanClasses.add(clazz);
        }

        for (Class<?> clazz : configurations) {
            if (clazz.isAnnotation()) continue;
            beanClasses.add(clazz);
        }
        for(Class<?> cls : beanClasses) {

            // 클래스 기반의 빈 생성
            createBean(cls);

            // 메서드 기반의 클래스 빈 생성
            if (cls.isAnnotationPresent(Configuration.class)) {
                createBeansFromConfiguration(cls);
            }
        }

    }

    public Object createBean(Class<?> cls) {
        String beanName = getBeanName(cls);

        if(beanMap.containsKey(beanName)) {
            return beanMap.get(beanName);
        }

        try {
            Constructor<?> constructor = cls.getDeclaredConstructors()[0];
            Class<?>[] paramTypes = constructor.getParameterTypes();
            Object[] args = new Object[paramTypes.length];

            for(int i = 0; i < paramTypes.length; i++) {
                String paramBeanName = getBeanName(paramTypes[i]);
                if(beanMap.containsKey(paramBeanName)) {
                    args[i] = beanMap.get(paramBeanName);
                } else {
                    args[i] = createBean(paramTypes[i]);
                }
            }

            Object bean = constructor.newInstance(args);
            beanMap.put(beanName, bean);
            return bean;

        } catch(Exception e) {
            throw new RuntimeException(e);
        }
    }

    private void createBeansFromConfiguration(Class<?> configurationClass) {
        Object configurationBean = createBean(configurationClass);

        for (Method method : configurationClass.getDeclaredMethods()) {
            if (!method.isAnnotationPresent(Bean.class)) continue;

            createBeanFromMethod(configurationBean, method);
        }
    }

    private Object createBeanFromMethod(Object configurationBean, Method method) {
        String beanName = method.getName();

        if (beanMap.containsKey(beanName)) {
            return beanMap.get(beanName);
        }

        try {
            Class<?>[] paramTypes = method.getParameterTypes();
            Object[] args = new Object[paramTypes.length];

            for (int i = 0; i < paramTypes.length; i++) {
                args[i] = getOrCreateBean(paramTypes[i]);
            }

            Object bean = method.invoke(configurationBean, args);
            beanMap.put(beanName, bean);
            return bean;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private Object getOrCreateBean(Class<?> cls) {
        String beanName = getBeanName(cls);

        if (beanMap.containsKey(beanName)) {
            return beanMap.get(beanName);
        }

        if (beanClasses.contains(cls)) {
            return createBean(cls);
        }

        for (Class<?> beanClass : beanClasses) {
            if (!beanClass.isAnnotationPresent(Configuration.class)) continue;

            for (Method method : beanClass.getDeclaredMethods()) {
                if (!method.isAnnotationPresent(Bean.class)) continue;
                if (!cls.isAssignableFrom(method.getReturnType())) continue;

                Object configurationBean = createBean(beanClass);
                return createBeanFromMethod(configurationBean, method);
            }
        }

        throw new RuntimeException("Cannot create bean for type: " + cls.getName());
    }

    public String getBeanName(Class<?> clazz) {
        return Introspector.decapitalize(clazz.getSimpleName());
    }

    public <T> T genBean(String beanName) {
        return (T) beanMap.get(beanName);
    }
}
