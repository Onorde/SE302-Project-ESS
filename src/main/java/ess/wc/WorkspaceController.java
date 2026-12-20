package ess.wc;

import ess.io.DatasetImporter;
import ess.io.ImportProblem;
import ess.io.ImportResult;

import javax.swing.SwingWorker;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;

public class WorkspaceController
{

    public enum State { AWAITING_INPUTS, READY, GENERATING, RESULT_AVAILABLE }

    public interface Listener
    {
        void workspaceChanged(Workspace workspace, State state);

        default void generationFinished(ScheduleResult result) {}

        default void generationFailed(String message) {}
    }

    private final DatasetImporter importer = new DatasetImporter();
    private final ScheduleGenerator generator = new ScheduleGenerator();
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();

    private Workspace workspace = Workspace.empty();
    private SwingWorker<ScheduleResult, Void> worker;
    private boolean generating = false;

    private int jobId = 0;


    public void addListener(Listener listener)
    {
        listeners.add(listener);
    }

    public void removeListener(Listener listener)
    {
        listeners.remove(listener);
    }

    public Workspace getWorkspace() { return workspace; }

    public State getState()
    {
        if (generating) return State.GENERATING;
        if (!workspace.hasInputs()) return State.AWAITING_INPUTS;
        return workspace.result() != null ? State.RESULT_AVAILABLE : State.READY;
    }


    public Outcome importClassrooms(Path path)
    {
        if (generating) return busy();

        try
        {
            ImportResult<Map<String, Integer>> result = importer.readClassrooms(path);
            if (result.hasProblems()) return Outcome.failed(texts(result.getProblems()));
            return commit(workspace.withRooms(result.getData(), path.getFileName().toString()), result.getData().size());
        }
        catch (IOException e)
        {
            return Outcome.failed(e.getMessage());
        }
    }

    public Outcome importAttendanceLists(Path path)
    {
        if (generating) return busy();

        try
        {
            ImportResult<Map<String, List<String>>> result = importer.readAttendanceLists(path);
            if (result.hasProblems()) return Outcome.failed(texts(result.getProblems()));
            return commit(workspace.withAttendance(result.getData(), path.getFileName().toString()), result.getData().size());
        }
        catch (IOException e)
        {
            return Outcome.failed(e.getMessage());
        }
    }

    public Outcome importCourseList(Path path)
    {
        return importIdList(path, true);
    }

    public Outcome importStudentList(Path path)
    {
        return importIdList(path, false);
    }

    private Outcome importIdList(Path path, boolean courses)
    {
        if (generating) return busy();

        try
        {
            ImportResult<List<String>> result = importer.readIdList(path);
            if (result.hasProblems()) return Outcome.failed(texts(result.getProblems()));

            Workspace candidate = courses ? workspace.withCourseIds(result.getData()) : workspace.withStudentIds(result.getData());
            return commit(candidate, result.getData().size());
        }
        catch (IOException e)
        {
            return Outcome.failed(e.getMessage());
        }
    }

    public Outcome removeCourseList()
    {
        if (generating) return busy();
        return commit(workspace.withCourseIds(List.of()), 0);
    }

    public Outcome removeStudentList()
    {
        if (generating) return busy();
        return commit(workspace.withStudentIds(List.of()), 0);
    }

    private Outcome commit(Workspace candidate, int count)
    {
        if (candidate.attendanceFile() != null)
        {
            List<ImportProblem> problems = importer.checkReferences(candidate.attendance(), candidate.attendanceFile(),
                    candidate.courseIds(), candidate.studentIds());
            if (!problems.isEmpty())
            {
                List<String> messages = new ArrayList<>(texts(problems));
                messages.add("");
                messages.add("The previous data was kept. Correct the source file, or remove the optional "
                        + "course/student list (File menu) and import again.");
                return Outcome.failed(messages);
            }
        }

        publish(candidate.withResult(null));
        return Outcome.ok(count);
    }


    public Outcome setPeriod(PeriodSettings period)
    {
        if (generating) return busy();

        List<String> errors = period.validate();
        if (!errors.isEmpty()) return Outcome.failed(errors);

        publish(workspace.withPeriod(period).withResult(null));
        return Outcome.ok(0);
    }


    public boolean generate()
    {
        State state = getState();
        if (state != State.READY && state != State.RESULT_AVAILABLE) return false;

        final Workspace input = workspace;
        final boolean reshuffle = input.result() != null;
        final int id = ++jobId;

        generating = true;
        fireChanged();

        worker = new SwingWorker<>()
        {
            @Override
            protected ScheduleResult doInBackground()
            {
                return generator.generate(input, reshuffle, () -> isCancelled());
            }

            @Override
            protected void done()
            {
                if (id != jobId || isCancelled()) return;

                generating = false;
                worker = null;

                try
                {
                    ScheduleResult result = get();
                    workspace = workspace.withResult(result);
                    fireChanged();
                    listeners.forEach(l -> l.generationFinished(result));
                }
                catch (ExecutionException e)
                {
                    Throwable cause = e.getCause() != null ? e.getCause() : e;
                    String message = cause.getMessage() != null ? cause.getMessage() : cause.toString();
                    fireChanged();
                    listeners.forEach(l -> l.generationFailed(message));
                }
                catch (InterruptedException e)
                {
                    Thread.currentThread().interrupt();
                    fireChanged();
                }
            }
        };
        worker.execute();
        return true;
    }

    public void cancelGeneration()
    {
        if (!generating) return;

        jobId++;
        generating = false;
        if (worker != null) worker.cancel(true);
        worker = null;
        fireChanged();
    }


    private void publish(Workspace next)
    {
        workspace = next;
        fireChanged();
    }

    private void fireChanged()
    {
        State state = getState();
        listeners.forEach(l -> l.workspaceChanged(workspace, state));
    }

    private Outcome busy()
    {
        return Outcome.failed("A schedule is being generated. Wait for it to finish or cancel it first.");
    }

    private static List<String> texts(List<ImportProblem> problems)
    {
        return problems.stream().map(ImportProblem::toString).toList();
    }
}
