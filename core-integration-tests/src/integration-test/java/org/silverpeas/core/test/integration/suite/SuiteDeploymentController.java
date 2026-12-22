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
package org.silverpeas.core.test.integration.suite;

import org.jboss.arquillian.container.spi.client.deployment.DeploymentScenario;
import org.jboss.arquillian.container.spi.event.DeployManagedDeployments;
import org.jboss.arquillian.container.spi.event.UnDeployManagedDeployments;
import org.jboss.arquillian.container.spi.event.container.AfterDeploy;
import org.jboss.arquillian.container.test.impl.client.deployment.event.GenerateDeployment;
import org.jboss.arquillian.core.api.Event;
import org.jboss.arquillian.core.api.Instance;
import org.jboss.arquillian.core.api.InstanceProducer;
import org.jboss.arquillian.core.api.annotation.Inject;
import org.jboss.arquillian.core.api.annotation.Observes;
import org.jboss.arquillian.core.spi.EventContext;
import org.jboss.arquillian.test.spi.TestClass;
import org.jboss.arquillian.test.spi.annotation.ClassScoped;
import org.jboss.arquillian.test.spi.context.ClassContext;
import org.jboss.arquillian.test.spi.event.suite.AfterSuite;
import org.jboss.arquillian.test.spi.event.suite.BeforeSuite;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

/**
 * Deploys the archive of the integration tests only once, for all the test classes of the suite,
 * instead of once per test class as Arquillian does by default.
 * <p>
 * The archive is generated and deployed at the start of the suite from the {@link Deployment}
 * method of {@link IntegrationTestSuite}, and it is undeployed at the end of the suite. In
 * between, the generation, the deployment and the undeployment that Arquillian triggers for each
 * test class are intercepted: the deployment scenario of the suite is given to each test class,
 * and nothing is deployed nor undeployed. As the deployment scenario and the context of the
 * deployment are the same for all the test classes, the tests are run within the single
 * deployment.
 * </p>
 * <p>
 * This controller is run on the client side only, by the Arquillian runtime of the JVM that
 * launches the tests.
 * </p>
 *
 * @author mmoquillon
 */
public class SuiteDeploymentController {

  private static final Class<?> SUITE_CLASS = IntegrationTestSuite.class;
  private static final AtomicInteger DEPLOYMENT_COUNT = new AtomicInteger(0);

  @Inject
  private Instance<ClassContext> classContext;

  @Inject
  @ClassScoped
  private InstanceProducer<DeploymentScenario> classDeploymentScenario;

  @Inject
  private Event<GenerateDeployment> deploymentGeneration;

  @Inject
  private Event<DeployManagedDeployments> deployment;

  @Inject
  private Event<UnDeployManagedDeployments> undeployment;

  private DeploymentScenario suiteDeploymentScenario;
  private boolean suiteOperationOngoing = false;

  /**
   * Gets the number of archives actually deployed into the container since the start of the
   * suite. As the archive of the suite is the only one to be deployed, it is expected to be 1 once
   * the suite is started.
   *
   * @return the number of deployments into the container.
   */
  public static int getDeploymentCount() {
    return DEPLOYMENT_COUNT.get();
  }

  /**
   * Generates and deploys the archive of the suite once the containers are started.
   *
   * @param event the event of the start of the suite.
   */
  public void deploySuite(
      @SuppressWarnings("unused") @Observes(precedence = -100) BeforeSuite event) {
    runAsSuiteOperation(() -> {
      deploymentGeneration.fire(new GenerateDeployment(new TestClass(SUITE_CLASS)));
      suiteDeploymentScenario = classDeploymentScenario.get();
      deployment.fire(new DeployManagedDeployments());
      log("Integration test archive deployed for the whole suite");
    });
  }

  /**
   * Counts the archives actually deployed into the container.
   *
   * @param event the event of the end of the deployment of an archive.
   */
  public void countDeployment(@SuppressWarnings("unused") @Observes AfterDeploy event) {
    DEPLOYMENT_COUNT.incrementAndGet();
  }

  /**
   * Undeploys the archive of the suite before the containers are stopped.
   *
   * @param event the event of the end of the suite.
   */
  public void undeploySuite(
      @SuppressWarnings("unused") @Observes(precedence = 100) AfterSuite event) {
    if (suiteDeploymentScenario != null) {
      runAsSuiteOperation(() -> {
        classDeploymentScenario.set(suiteDeploymentScenario);
        undeployment.fire(new UnDeployManagedDeployments());
        log("Integration test archive undeployed");
      });
    }
  }

  /**
   * Gives the deployment scenario of the suite to each test class instead of generating one for
   * it.
   *
   * @param context the context of the deployment generation.
   */
  public void generateDeployment(@Observes EventContext<GenerateDeployment> context) {
    if (suiteOperationOngoing) {
      context.proceed();
    } else {
      classDeploymentScenario.set(suiteDeploymentScenario);
    }
  }

  /**
   * Deploys only the archive of the suite.
   *
   * @param context the context of the deployment.
   */
  public void deploy(@Observes EventContext<DeployManagedDeployments> context) {
    if (suiteOperationOngoing) {
      context.proceed();
    }
  }

  /**
   * Undeploys only the archive of the suite, at the end of the suite.
   *
   * @param context the context of the undeployment.
   */
  public void undeploy(@Observes EventContext<UnDeployManagedDeployments> context) {
    if (suiteOperationOngoing) {
      context.proceed();
    }
  }

  private void runAsSuiteOperation(Runnable operation) {
    ClassContext context = classContext.get();
    context.activate(SUITE_CLASS);
    suiteOperationOngoing = true;
    try {
      operation.run();
    } finally {
      suiteOperationOngoing = false;
      context.deactivate();
    }
  }

  private static void log(String message) {
    Logger.getLogger(SuiteDeploymentController.class.getName()).info(message);
  }
}
