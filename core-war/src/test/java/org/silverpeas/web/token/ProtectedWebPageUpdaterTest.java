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
package org.silverpeas.web.token;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.silverpeas.core.security.authorization.ForbiddenRuntimeException;
import org.silverpeas.core.security.token.Token;
import org.silverpeas.core.test.unit.extention.JEETestContext;
import org.silverpeas.core.web.token.SynchronizerTokenService;
import org.silverpeas.core.web.util.VolatileSecurityTokenSupplier;
import org.silverpeas.core.web.util.viewgenerator.html.JavascriptPluginInclusion;
import org.silverpeas.kernel.test.annotations.TestManagedMock;
import org.silverpeas.kernel.test.annotations.TestedBean;
import org.silverpeas.kernel.test.extension.EnableSilverTestEnv;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.PrintWriter;
import java.io.StringWriter;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

/**
 * Tests on the consumption of the volatile security token by the {@link ProtectedWebPageUpdater}
 * servlet: only a token generated for the protection of the web pages is accepted.
 *
 * @author mmoquillon
 */
@EnableSilverTestEnv(context = JEETestContext.class)
class ProtectedWebPageUpdaterTest {

  private static final String TOKEN_ID = "token-id";
  private static final String TOKEN_VALUE = "token-value";

  @TestManagedMock
  private SynchronizerTokenService tokenService;
  @TestManagedMock
  private VolatileSecurityTokenSupplier tokenSupplier;
  @TestedBean
  private ProtectedWebPageUpdater servlet;

  private HttpServletRequest request;
  private HttpServletResponse response;

  @BeforeEach
  void setUp() throws Exception {
    request = mock(HttpServletRequest.class);
    when(request.getParameter("tkn1")).thenReturn(TOKEN_ID);
    when(request.getParameter("tkn2")).thenReturn(TOKEN_VALUE);
    response = mock(HttpServletResponse.class);
    when(response.getWriter()).thenReturn(new PrintWriter(new StringWriter()));
    when(tokenService.getSessionToken(any(HttpServletRequest.class))).thenReturn(mock(Token.class));
    when(tokenService.getNavigationToken(any(HttpServletRequest.class))).thenReturn(mock(Token.class));
    doThrow(new ForbiddenRuntimeException("The security token doesn't match!"))
        .when(tokenSupplier).consume(any(), any(), any());
  }

  @Test
  void aTokenGeneratedForTheWebPagesIsAccepted() {
    doNothing().when(tokenSupplier)
        .consume(JavascriptPluginInclusion.SILVERPEAS_TOKENIZING, TOKEN_ID, TOKEN_VALUE);

    servlet.doGet(request, response);

    verify(response, never()).setStatus(anyInt());
  }

  @Test
  void aTokenGeneratedForAnotherFunctionIsRefused() throws Exception {
    doNothing().when(tokenSupplier).consume("ChangePassword", TOKEN_ID, TOKEN_VALUE);

    servlet.doGet(request, response);

    verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
    // the status would be lost once the response is committed by the closing of its writer
    verify(response, never()).getWriter();
  }
}
