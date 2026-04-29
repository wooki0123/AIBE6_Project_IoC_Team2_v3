package com.ll.framework.ioc;

import com.ll.framework.ioc.annotations.Bean;
import com.ll.framework.ioc.annotations.Repository;
import com.ll.framework.ioc.annotations.Service;
import org.reflections.Reflections;
import org.reflections.scanners.MethodAnnotationsScanner;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class ApplicationContext {
    Map<String, Object> beans = new HashMap<>();

    public ApplicationContext(String basePackage) {
        Reflections reflections = new Reflections(basePackage);
        Set<Class<?>> classes = new HashSet<>();
        // 메서드 어노테이션 스캔을 위한 스캐너 Reflection 라이브러리 생성
        Reflections methodReflections = new Reflections(basePackage, new MethodAnnotationsScanner());
        // 빈 어노테이션 Set
        Set<Method> methods = new HashSet<>();
        classes.addAll(reflections.getTypesAnnotatedWith(Service.class));
        classes.addAll(reflections.getTypesAnnotatedWith(Repository.class));
        //빈은 메서드에 붙이는 어노테이션으로, getMethodsAnnotatedWith로 불러오기
        methods.addAll(methodReflections.getMethodsAnnotatedWith(Bean.class));

        try {
            for (Class<?> beanClass : classes) {
                if (beanClass.isInterface() || beanClass.isAnnotation()) continue;
                Constructor<?> constructor = beanClass.getDeclaredConstructors()[0];
                if (constructor.getParameterTypes().length == 0) {
                    beans.put(toBeanName(beanClass), constructor.newInstance());
                }
            }
            // classes.size()만큼 반복해 모든 빈이 등록될 때까지 순회
            for (int pass = 0; pass < classes.size(); pass++) {
                for (Class<?> beanClass : classes) {
                    if (beanClass.isInterface() || beanClass.isAnnotation()) continue;
                    // 이미 등록된 빈은 건너뜀
                    if (beans.containsKey(toBeanName(beanClass))) continue;
                    Constructor<?> constructor = beanClass.getDeclaredConstructors()[0];
                    if (constructor.getParameterTypes().length > 0) {
                        Object[] params = new Object[constructor.getParameterTypes().length];
                        for (int i = 0; i < params.length; i++) {
                            params[i] = beans.get(toBeanName(constructor.getParameterTypes()[i]));
                        }
                        // 의존 빈이 아직 등록되지 않은 경우 이번 pass에서 건너뜀
                        if (params[0] != null) {
                            beans.put(toBeanName(beanClass), constructor.newInstance(params));
                        }
                    }
                }
            }

            for (Method method : methods) {
                Class<?> methodClass = method.getDeclaringClass();
                Constructor<?> constructor = methodClass.getDeclaredConstructors()[0];
                Object instance = constructor.newInstance();
                if (method.getParameterTypes().length == 0) {
                    beans.put(method.getName(), method.invoke(instance));
                }
            }

            // 의존관계가 있는 @Bean 메서드 처리
            for (Method method : methods) {
                Class<?> methodClass = method.getDeclaringClass();
                Constructor<?> constructor = methodClass.getDeclaredConstructors()[0];
                Object instance = constructor.newInstance();
                if (method.getParameterTypes().length > 0) {
                    Object[] params = new Object[method.getParameterTypes().length];
                    for (int i = 0; i < params.length; i++) {
                        Class<?> paramType = method.getParameterTypes()[i];
                        // 파라미터 이름 대신 타입으로 이미 등록된 빈을 찾아 주입
                        for (Object bean : beans.values()) {
                            if (paramType.isInstance(bean)) {
                                params[i] = bean;
                                break;
                            }
                        }
                    }
                    beans.put(method.getName(), method.invoke(instance, params));
                }
            }

        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private String toBeanName(Class<?> beanClass) {
        return beanClass.getSimpleName().substring(0, 1).toLowerCase() + beanClass.getSimpleName().substring(1);
    }

    public void init() {
    }

    public <T> T genBean(String beanName) {
        return (T) beans.get(beanName);
    }
}
