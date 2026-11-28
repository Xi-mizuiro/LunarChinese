package lunarzh;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 所有被构造出来的 webosr Browser 都会登记到这里（由字节码 hook 调用） */
public final class BrowserRegistry {
    public static final List<Object> ALL = Collections.synchronizedList(new ArrayList<Object>());

    public static void add(Object browser) {
        if (browser == null) return;
        for (Object o : ALL) if (o == browser) return;
        ALL.add(browser);
    }
}
