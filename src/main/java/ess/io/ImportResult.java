package ess.io;

import java.util.List;

public class ImportResult<T> {

    private T data;
    private List<ImportProblem> problems;

    public ImportResult(T data, List<ImportProblem> problems) {
        this.data = data;
        this.problems = problems;
    }

    public T getData() {
        return data;
    }

    public List<ImportProblem> getProblems() {
        return problems;
    }

    public boolean hasProblems() {
        return !problems.isEmpty();
    }
}
