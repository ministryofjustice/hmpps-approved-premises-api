# Approved Premises API (now Community Accommodation)

test

This is the shared backend for the Community Accommodation User Interfaces

- [CAS1 - Approved Premises](https://github.com/ministryofjustice/hmpps-approved-premises-ui)
- [CAS2 - Short-Term Accommodation](https://github.com/ministryofjustice/hmpps-community-accommodation-tier-2-ui)
- [CAS3 - Temporary Accommodation ](https://github.com/ministryofjustice/hmpps-temporary-accommodation-ui)

### Java install

To install Java you can use sdkman:

* Uninstall/unconfigure any other tool used to manage JDKs (e.g. jenv)
* Install sdkman using the instructions on the [website](https://sdkman.io/)
* Add source `"$HOME/.sdkman/bin/sdkman-init.sh` into `.zshrc` to ensure it's available in all terminals
* In the project root run `sdk env install` to install the correct version of java
* It's advised to set the project java version as system-wide default, allowing ap-tools to be run from anywhere e.g. `sdk default java <installed-version-here>`

## Running Tests

To run tests, you'll need to first start some dependencies using:

```shell
./script/test_database
```

Whilst you can run all the tests locally using `./script/test`, this takes quite a long time. Instead, it's recommended that you run specific tests of interest locally and rely on github to run the full suite which runs batches concurrently.

## Running the Application

To run the application locally, use [ap-tools README](https://github.com/ministryofjustice/hmpps-approved-premises-tools/blob/main/README.md)

## Making requests to the application

Most endpoints require a JWT from HMPPS Auth - an instance of this runs in Docker locally on port 9091 (via ap-tools). You can get a JWT by running:

```
script/get_client_credentials_jwt
```

The `access_token` value in the output is the JWT.  These are valid for 20 minutes.

This value is then included in the Authorization header on requests to the API, as a bearer token, e.g.

```
Authorization: Bearer {the JWT}
```

## Coding Notes

## Divergence from the hmpps kotlin template

HMPPS provide a [kotlin template project](https://github.com/ministryofjustice/hmpps-template-kotlin)

Whilst we should remain aligned with the template, there are some areas that we diverge

* We use pattern matching rules to apply security, where as the sample [ResourceSecurityTest](https://github.com/ministryofjustice/hmpps-template-kotlin/blob/main/src/test/kotlin/uk/gov/justice/digital/hmpps/templatepackagename/integration/ResourceSecurityTest.kt) expects use of @PreAuthorize annotations. For this reason we do not include this test. AuthTest provides from top level authentication tests, and each individual end test ensures a token is required with a suitable role

### Load tests

* Load tests are managed in the [hmpps-load-testing-probation](https://github.com/ministryofjustice/hmpps-load-testing-probation) repo

### Documentation

* Architectural decisions are documented in [doc/architecture/decisions](doc/architecture/decisions)
* Miscellaneous guidance is provided in [doc/how-to](doc/how-to)

### Linting / Static Analysis

There is are linting and static analysis checks in the build pipeline. You can lint and check for issues before pushing by running

```bash
./gradlew ktlintFormat && ./gradlew detekt
```

Alternatively, you can use [prek](https://github.com/j178/prek) to automatically run the baseline check on every commit. To set up prek, run:

```bash
prek install
```

## Infrastructure

The service is deployed to the [MoJ Cloud Platform](https://user-guide.cloud-platform.service.justice.gov.uk). This is 
managed by Kubernetes and Helm Charts which reside within this repo at [`./helm_deploy`](./helm_deploy/approved-premises-api/).

To get set up with Kubernetes and configure your system so that the `kubectl` command authenticates, see this 
[[MoJ guide to generating a 'kube' config](https://user-guide.cloud-platform.service.justice.gov.uk/documentation/getting-started/kubectl-config.html#generating-a-kubeconfig-file)].

You should then be able to run `kubectl` commands, e.g. to list the 'pods' in a given 'namespace':

```bash
$ kubectl -n hmpps-community-accommodation-dev get pods

NAME                                                READY   STATUS    RESTARTS   AGE
hmpps-approved-premises-api-655968557b-5qlbc        1/1     Running   0          83m
hmpps-approved-premises-api-655968557b-bp7v9        1/1     Running   0          83m
hmpps-approved-premises-ui-5cf65777bf-bqtlc         1/1     Running   0          74m
hmpps-approved-premises-ui-5cf65777bf-n4j89         1/1     Running   0          74m
hmpps-temporary-accommodation-ui-67b49b8dcd-p85pt   1/1     Running   0          125m
hmpps-temporary-accommodation-ui-67b49b8dcd-tgjd5   1/1     Running   0          125m
```
**NB**: this [`kubectl` cheatsheet](https://kubernetes.io/docs/reference/kubectl/cheatsheet/) is a good reference to 
other commands you may need.

### Environments

[Details of the different environments and their roles can be found in
Confluence](https://dsdmoj.atlassian.net/wiki/spaces/AP/pages/5001478252/CAS+Environments+URLs).

## Release process

Our release process aligns with the other CAS teams and as such [lives in Confluence](https://dsdmoj.atlassian.net/wiki/spaces/AP/pages/4247847062/Release+process).

## Docker Build

We follow the docker build process/workflow established by the hmpps-template-kotlin. For information on how to build docker image locally, see that project's [README](https://github.com/ministryofjustice/hmpps-template-kotlin/blob/main/README.md)
