package bench.core;

import java.util.List;

public record PageResult(long total, List<?> rows) {
}
