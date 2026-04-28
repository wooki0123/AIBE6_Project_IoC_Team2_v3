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
            for (Class<?> beanClass : classes) {
                if (beanClass.isInterface() || beanClass.isAnnotation()) continue;
                Constructor<?> constructor = beanClass.getDeclaredConstructors()[0];
                if (constructor.getParameterTypes().length > 0) {
                    Object[] params = new Object[constructor.getParameterTypes().length];
                    for (int i = 0; i < params.length; i++) {
                        params[i] = beans.get(toBeanName(constructor.getParameterTypes()[i]));
                    }
                    beans.put(toBeanName(beanClass), constructor.newInstance(params));
                }
            }
            // @Bean 이 있는 메서드 순회
            for (Method method : methods) {
                // 해당 메서드가 있는 클래스 저장
                Class<?> methodClass = method.getDeclaringClass();
                // 저장된 클래스의 생성자 저장
                Constructor<?> constructor = methodClass.getDeclaredConstructors()[0];
                // 해당 생성자의 인스턴스 생성
                Object instance = constructor.newInstance();
                // 파라미터가 없는 경우에 의존관계가 없는 빈 생성
                if (method.getParameterTypes().length == 0) {
                    beans.put(method.getName(), method.invoke(instance));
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
