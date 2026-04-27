package com.ll.framework.ioc;

import com.ll.framework.ioc.annotations.Bean;
import com.ll.framework.ioc.annotations.Component;
import com.ll.framework.ioc.annotations.Configuration;
import com.ll.standard.util.Ut;
import org.reflections.Reflections;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public class ApplicationContext {
    private final String basePackage;
    private final Map<String, Object> beans = new HashMap<>();

    public ApplicationContext(String basePackage) {
        this.basePackage = basePackage;
    }

    public void init() {
        Reflections reflections = new Reflections(basePackage);
        Set<Class<?>> classes = reflections.getTypesAnnotatedWith(Component.class);

        // 1단계: 기본 생성자 있는 빈 먼저 생성
        for (Class<?> clazz : classes) {
            if (clazz.isAnnotation()) continue;

            Constructor<?> constructor = clazz.getDeclaredConstructors()[0];
            if (constructor.getParameterTypes().length == 0) {
                try {
                    String beanName = Ut.str.lcfirst(clazz.getSimpleName());
                    Object instance = constructor.newInstance();
                    beans.put(beanName, instance);
                } catch (Exception e) {
                    throw new RuntimeException("빈 생성 실패: " + clazz.getName(), e);
                }
            }
        }

        // 2단계: 생성자 파라미터 있는 빈 생성
        for (Class<?> clazz : classes) {
            if (clazz.isAnnotation()) continue;

            Constructor<?> constructor = clazz.getDeclaredConstructors()[0];
            if (constructor.getParameterTypes().length > 0) {
                try {
                    String beanName = Ut.str.lcfirst(clazz.getSimpleName());
                    Class<?>[] paramTypes = constructor.getParameterTypes();
                    Object[] args = new Object[paramTypes.length];

                    for (int i = 0; i < paramTypes.length; i++) {
                        for (Object existingBean : beans.values()) {
                            if (paramTypes[i].isInstance(existingBean)) {
                                args[i] = existingBean;
                                break;
                            }
                        }
                    }

                    Object instance = constructor.newInstance(args);
                    beans.put(beanName, instance);
                } catch (Exception e) {
                    throw new RuntimeException("빈 생성 실패: " + clazz.getName(), e);
                }
            }
        }

        // 3단계: @Bean 파라미터 없는 메서드 먼저
        Map<String, Object> newBeans3 = new HashMap<>();
        for (Object bean : beans.values()) {
            Class<?> clazz = bean.getClass();
            if (!clazz.isAnnotationPresent(Configuration.class)) continue;

            for (Method method : clazz.getDeclaredMethods()) {
                if (!method.isAnnotationPresent(Bean.class)) continue;
                if (method.getParameterTypes().length > 0) continue;

                try {
                    String beanName = method.getName();
                    Object instance = method.invoke(bean);
                    newBeans3.put(beanName, instance);
                } catch (Exception e) {
                    throw new RuntimeException("@Bean 생성 실패: " + method.getName(), e);
                }
            }
        }
        beans.putAll(newBeans3);

        // 4단계: @Bean 파라미터 있는 메서드
        Map<String, Object> newBeans4 = new HashMap<>();
        for (Object bean : beans.values()) {
            Class<?> clazz = bean.getClass();
            if (!clazz.isAnnotationPresent(Configuration.class)) continue;

            for (Method method : clazz.getDeclaredMethods()) {
                if (!method.isAnnotationPresent(Bean.class)) continue;
                if (method.getParameterTypes().length == 0) continue;

                try {
                    String beanName = method.getName();
                    Class<?>[] paramTypes = method.getParameterTypes();
                    Object[] args = new Object[paramTypes.length];

                    for (int i = 0; i < paramTypes.length; i++) {
                        for (Object existingBean : beans.values()) {
                            if (paramTypes[i].isInstance(existingBean)) {
                                args[i] = existingBean;
                                break;
                            }
                        }
                    }

                    Object instance = method.invoke(bean, args);
                    newBeans4.put(beanName, instance);
                } catch (Exception e) {
                    throw new RuntimeException("@Bean 생성 실패: " + method.getName(), e);
                }
            }
        }
        beans.putAll(newBeans4);
    }

    public <T> T genBean(String beanName) {
        return (T) beans.get(beanName);
    }
}