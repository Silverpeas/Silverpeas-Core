/**
 * The tables of the application used by the tests of the notifications about the user roles,
 * out of the production schema.
 */
CREATE TABLE SC_MyComponent_Resources
(
    id             BIGINT        NOT NULL,
    instanceId     VARCHAR(50)   NOT NULL,
    name           VARCHAR(128)  NOT NULL,
    description    VARCHAR       NOT NULL DEFAULT '',
    creationDate   DATETIME      NOT NULL,
    updateDate     DATETIME      NOT NULL,
    creator        VARCHAR(50)   NOT NULL,
    updater        VARCHAR(50)   NOT NULL ,
    validator      VARCHAR(50),
    validationDate DATETIME,
    CONSTRAINT PK_MyComponent_Resources PRIMARY KEY (id)
);

CREATE TABLE SC_MyComponent_Validators
(
    resourceId  VARCHAR(50) NOT NULL,
    validatorId VARCHAR(50) NOT NULL,
    CONSTRAINT PK_MyComponent_Validator PRIMARY KEY (resourceId, validatorId),
    CONSTRAINT FK_MyComponent_Resources FOREIGN KEY (resourceId) REFERENCES SC_MyComponent_Resources(id)
);
