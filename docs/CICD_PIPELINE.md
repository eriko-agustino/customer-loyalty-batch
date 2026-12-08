# CI/CD Pipeline Guide (GitHub → CodePipeline → CodeBuild → ECR → AWS Batch)

## Pipeline Architecture

```text
GitHub (push to main)
   │
   ▼
AWS CodePipeline (Source Stage via CodeConnections)
   │
   ▼
AWS CodeBuild (uses buildspec.yml)
   ├── 1. mvn -B test (blocks deployment if any test fails)
   ├── 2. docker build tagged with Git commit SHA (7 chars) + latest
   ├── 3. docker push to Amazon ECR
   └── 4. aws batch register-job-definition (registers new revision)
```

> **Important:** Deployment **only** registers a new AWS Batch Job Definition revision. Production batch jobs are **never** executed automatically during deployment; they run solely via EventBridge schedules or manual `aws batch submit-job`.

---

## Configuration Steps

### 1. CodeBuild Project Setup
1. Create an AWS CodeBuild project (e.g. `customer-loyalty-build`):
   - **Environment**: Managed image, `aws/codebuild/amazonlinux2-x86_64-standard:5.0`, **Privileged** flag enabled (required for `docker build`).
   - **Buildspec**: Use `buildspec.yml` from repository root.
   - **Environment variables**:
     - `AWS_REGION`: e.g. `ap-northeast-1`
     - `ECR_REPOSITORY`: `customer-loyalty`
     - `RDS_ENDPOINT`: your RDS PostgreSQL endpoint
     - `RDS_SECRET_ARN`: secret name/ARN suffix in Secrets Manager
     - `S3_REPORT_BUCKET`: your S3 report bucket name
2. Attach the policy in `aws/iam/codebuild-service-role-policy.json` to the CodeBuild service role.

### 2. CodePipeline Setup
1. **Source Stage**:
   - Provider: **GitHub (Version 2)** via AWS CodeConnections.
   - Repository & Branch: `main`.
2. **Build Stage**:
   - Provider: **AWS CodeBuild**.
   - Project name: `customer-loyalty-build`.
   - Input artifact: `SourceArtifact`.

### 3. Verifying a Deployment
1. Push a commit to `main`.
2. Confirm CodeBuild runs `mvn -B test` and all 14 tests pass.
3. Confirm the new `<commit-sha>` tag appears in Amazon ECR.
4. Confirm a new revision of `customer-loyalty-batch-job` is registered in AWS Batch (`aws batch describe-job-definitions --job-definition-name customer-loyalty-batch-job`).
