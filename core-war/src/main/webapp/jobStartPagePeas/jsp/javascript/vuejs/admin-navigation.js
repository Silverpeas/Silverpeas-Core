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

//# sourceURL=/jobStartPagePeas/jsp/javascript/vuejs/admin-navigation.js

(function() {
  const repository = new VueJsAsyncComponentTemplateRepository(
      webContext + '/jobStartPagePeas/jsp/javascript/vuejs/admin-navigation-templates.jsp');

  SpVue.component('admin-navigation', repository.get('root', {
    mixins : [VuejsApiMixin],
    data : function() {
      return {
        navigation : JSON.parse(document.getElementById('admin-navigation').dataset.navigation)
      };
    },
    created : function() {
      this.extendApiWith({
        injectData : function(data) {
          this.navigation = data;
        }
      });
    },
    computed : {
      spacePath : function() {
        if (!this.navigation.currentRootSpace) {
          return [];
        }
        return [this.navigation.currentRootSpace, ...(this.navigation.spacePath || [])];
      },
      currentSpace : function() {
        return this.spacePath.at(-1);
      },
      visibleSpaces : function() {
        return this.currentSpace ? this.navigation.spaces : this.navigation.rootSpaces;
      }
    },
    watch : {
      navigation : function() {
        if (this.$refs.panel?.contains(document.activeElement)) {
          this.$nextTick(function() {
            if (document.activeElement === document.body) {
              const nextControl = this.$refs.currentSpaceControl ||
                  this.$refs.panel.querySelector('button');
              nextControl?.focus();
            }
          });
        }
      }
    },
    methods : {
      openSpace : function(space) {
        if (!space || !this.navigation.currentRootSpace ||
            space.id === this.navigation.currentRootSpace.id) {
          jumpToSpace(space?.id);
        } else {
          jumpToSubSpace(space.id);
        }
      },
      goBack : function() {
        this.openSpace(this.spacePath.at(-2));
      },
      openApplication : function(application) {
        jumpToComponent(application.id);
      }
    }
  }));
})();
