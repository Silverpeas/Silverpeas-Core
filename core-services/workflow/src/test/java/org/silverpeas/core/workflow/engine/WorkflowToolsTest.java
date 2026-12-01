/*
 * Copyright (C) 2000 - 2026 Silverpeas
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * As a special exception to the terms and conditions of version 3.0 of
 * the GPL, you may redistribute this Program in connection with Free/Libre
 * Open Source Software ("FLOSS") applications as described in Silverpeas's
 * FLOSS exception.  You should have received a copy of the text describing
 * the FLOSS exception, and it is also available here:
 * "https://www.silverpeas.org/legal/floss_exception.html"
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package org.silverpeas.core.workflow.engine;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.core.workflow.api.ErrorManager;
import org.silverpeas.core.workflow.api.ProcessInstanceManager;
import org.silverpeas.core.workflow.api.ProcessModelManager;
import org.silverpeas.core.workflow.api.TaskManager;
import org.silverpeas.core.workflow.api.UserManager;
import org.silverpeas.core.workflow.api.WorkflowEngine;
import org.silverpeas.core.workflow.api.WorkflowException;
import org.silverpeas.core.workflow.api.event.GenericEvent;
import org.silverpeas.core.workflow.api.instance.Actor;
import org.silverpeas.core.workflow.api.instance.UpdatableHistoryStep;
import org.silverpeas.core.workflow.api.instance.UpdatableProcessInstance;
import org.silverpeas.core.workflow.api.model.Action;
import org.silverpeas.core.workflow.api.model.Consequence;
import org.silverpeas.core.workflow.api.model.Consequences;
import org.silverpeas.core.workflow.api.model.ProcessModel;
import org.silverpeas.core.workflow.api.model.QualifiedUsers;
import org.silverpeas.core.workflow.api.model.State;
import org.silverpeas.core.workflow.api.model.Triggers;
import org.silverpeas.core.workflow.api.task.Task;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.annotations.TestManagedMocks;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;
import org.silverpeas.kernel.test.util.Reflections;

import java.util.Collections;
import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests on the processing by the workflow engine of the consequences of an action performed
 * on a process instance.
 * @author mmoquillon
 */
@EnableSilverTestEnv(context = JEETestContext.class)
@TestManagedMocks({ProcessModelManager.class, ProcessInstanceManager.class, UserManager.class,
    WorkflowEngine.class, ErrorManager.class})
class WorkflowToolsTest {

  private static final String ACTION_NAME = "deleteRequest";
  private static final String ACTIVE_STATE_NAME = "published";

  @TestManagedMock
  private TaskManager taskManager;

  private ProcessModel model;
  private UpdatableProcessInstance instance;
  private GenericEvent event;
  private UpdatableHistoryStep step;
  private State activeState;
  private Task workingUserTask;

  @BeforeEach
  void prepareAnInstanceInAnActiveState() throws WorkflowException {
    model = mock(ProcessModel.class);
    activeState = aStateInModel(ACTIVE_STATE_NAME);
    when(model.getStates()).thenReturn(new State[]{activeState});
    instance = mock(UpdatableProcessInstance.class);
    when(instance.getProcessModel()).thenReturn(model);
    when(instance.getActiveStates()).thenReturn(new String[]{ACTIVE_STATE_NAME});
    when(instance.getActors(any(), any())).thenReturn(new Actor[0]);
    Actor[] workingUsers = new Actor[]{mock(Actor.class)};
    when(instance.getWorkingUsers(ACTIVE_STATE_NAME)).thenReturn(workingUsers);
    workingUserTask = mock(Task.class);
    when(taskManager.createTasks(workingUsers, instance)).thenReturn(new Task[]{workingUserTask});

    event = mock(GenericEvent.class);
    when(event.getActionName()).thenReturn(ACTION_NAME);
    when(event.getResolvedState()).thenReturn(activeState);
    step = mock(UpdatableHistoryStep.class);
  }

  /**
   * The WorkflowHub keeps the first resolved managers in a static singleton. It is reset so that
   * the next test gets its own mocks.
   */
  @AfterEach
  void clearWorkflowHub() {
    Reflections.setStaticField(WorkflowHub.class, "instance", null);
  }

  @Test
  void aKillConsequenceEndsTheProcessInstance() throws WorkflowException {
    actionWithConsequences(aKillConsequence(Collections.emptyList()));

    boolean done = WorkflowTools.processAction(instance, event, step, true);

    assertThat(done, is(true));
    verify(taskManager).unAssignTask(workingUserTask);
    verify(instance).removeWorkingUsers(activeState);
    verify(instance).removeInterestedUsers(activeState);
    verify(instance, never()).addActiveState(any());
  }

  @Test
  void aKillConsequenceStillNotifiesTheUsersBeforeEndingTheProcessInstance()
      throws WorkflowException {
    QualifiedUsers notifiedUsers = mock(QualifiedUsers.class);
    when(notifiedUsers.getMessage()).thenReturn("The request has been deleted");
    Actor notifiedActor = mock(Actor.class);
    Actor[] notifiedActors = new Actor[]{notifiedActor};
    when(instance.getActors(notifiedUsers, null)).thenReturn(notifiedActors);
    Task notificationTask = mock(Task.class);
    when(taskManager.createTasks(notifiedActors, instance)).thenReturn(
        new Task[]{notificationTask});
    actionWithConsequences(aKillConsequence(List.of(notifiedUsers)));

    boolean done = WorkflowTools.processAction(instance, event, step, true);

    assertThat(done, is(true));
    verify(taskManager).notifyActor(eq(notificationTask), any(), eq(notifiedActor),
        eq("The request has been deleted"), anyBoolean());
  }

  @Test
  void aConsequenceWithoutKillKeepsTheProcessInstanceAlive() throws WorkflowException {
    State targetState = aStateInModel("archived");
    when(model.getStates()).thenReturn(new State[]{activeState, targetState});
    Consequence consequence = aConsequence(false, Collections.emptyList());
    when(consequence.getTargetStates()).thenReturn(new State[]{targetState});
    actionWithConsequences(consequence);

    boolean done = WorkflowTools.processAction(instance, event, step, true);

    assertThat(done, is(false));
    verify(instance).addActiveState(targetState);
    verify(instance).removeActiveState(activeState);
  }

  private State aStateInModel(String name) {
    State state = mock(State.class);
    when(state.getName()).thenReturn(name);
    when(model.getState(name)).thenReturn(state);
    return state;
  }

  private void actionWithConsequences(Consequence... consequences) throws WorkflowException {
    Consequences actionConsequences = mock(Consequences.class);
    when(actionConsequences.getConsequenceList()).thenReturn(List.of(consequences));
    Action action = mock(Action.class);
    when(action.getConsequences()).thenReturn(actionConsequences);
    when(model.getAction(ACTION_NAME)).thenReturn(action);
  }

  private static Consequence aKillConsequence(List<QualifiedUsers> notifiedUsers) {
    return aConsequence(true, notifiedUsers);
  }

  private static Consequence aConsequence(boolean kill, List<QualifiedUsers> notifiedUsers) {
    Consequence consequence = mock(Consequence.class);
    when(consequence.getKill()).thenReturn(kill);
    when(consequence.getTargetStates()).thenReturn(new State[0]);
    when(consequence.getUnsetStates()).thenReturn(new State[0]);
    when(consequence.getNotifiedUsers()).thenReturn(notifiedUsers);
    Triggers triggers = mock(Triggers.class);
    when(triggers.iterateTrigger()).thenReturn(Collections.emptyIterator());
    when(consequence.getTriggers()).thenReturn(triggers);
    return consequence;
  }
}
