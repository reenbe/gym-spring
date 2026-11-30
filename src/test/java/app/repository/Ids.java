package app.repository;

import java.lang.reflect.Field;

final class Ids {

    private Ids() {
    }

    static void assign(Object entity, int id) {
        Class<?> type = entity.getClass();
        while (type != null) {
            try {
                Field field = type.getDeclaredField("id");
                field.setAccessible(true);
                field.set(entity, id);
                return;
            } catch (NoSuchFieldException e) {
                type = type.getSuperclass();
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalStateException("у класса нет поля id: " + entity.getClass());
    }
}
