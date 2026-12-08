# AWS Deployment Guide (ECS/Fargate Batch + RDS PostgreSQL + S3 + EventBridge)

This guide explains how to deploy the **Customer Loyalty Point Batch System** to AWS without hardcoding any credentials.

## 1. AWS Architecture

```text
Amazon EventBridge (Cron Schedules)
        │  (batch:SubmitJob with job-specific CLI command)
        ▼
AWS Batch (Job Queue -> Fargate Compute Environment)
        │  (pulls Docker image)
        ├──────────────────► Amazon ECR
        │  (reads/writes JPA + Flyway + Spring Batch metadata)
        ├──────────────────► Amazon RDS for PostgreSQL (Private Subnets)
        │  (uploads CSV loyalty reports via IAM Job Role)
        ├──────────────────► Amazon S3
        │  (streams container stdout/stderr)
        └──────────────────► Amazon CloudWatch Logs (/aws/batch/customer-loyalty)
```

### Design Principles
- **No hardcoded credentials**: Database credentials are stored in **AWS Secrets Manager** and injected at container startup; S3 access uses the **IAM Job Role** (`LoyaltyBatchJobRole`).
- **Serverless compute**: AWS Batch on **Fargate** runs containers only when triggered by EventBridge or manual submission.
- **Schema safety**: Flyway automatically applies `V1__init_schema.sql` and `V2__spring_batch_schema.sql` against RDS PostgreSQL on startup (`ddl-auto: validate`).

---

## 2. IAM Roles & Permissions

Create three IAM roles (with the policies in `aws/iam/`):

1. **`LoyaltyBatchExecutionRole`** (Trusted entity: `ecs-tasks.amazonaws.com`)
   - Attach policy: `aws/iam/batch-execution-role-policy.json`
   - Purpose: Allows Fargate to pull images from ECR, write logs to CloudWatch, and read RDS secrets from Secrets Manager.
2. **`LoyaltyBatchJobRole`** (Trusted entity: `ecs-tasks.amazonaws.com`)
   - Attach policy: `aws/iam/batch-task-role-policy.json`
   - Purpose: Allows the Spring Boot container (`S3ReportStorageService`) to upload CSV reports to Amazon S3.
3. **`LoyaltyEventBridgeBatchRole`** (Trusted entity: `events.amazonaws.com`)
   - Attach policy: `aws/iam/eventbridge-batch-role-policy.json`
   - Purpose: Allows EventBridge rules to submit jobs to the AWS Batch Job Queue.

---

## 3. Step-by-Step AWS Setup (AWS CLI)

Set common shell variables first:
```bash
export AWS_REGION=ap-northeast-1
export AWS_ACCOUNT_ID=$(aws sts get-caller-identity --query Account --output text)
export S3_REPORT_BUCKET=customer-loyalty-reports-${AWS_ACCOUNT_ID}
```

### Step 3.1: Amazon ECR Repository & Initial Image Push
```bash
aws ecr create-repository \
  --repository-name customer-loyalty \
  --image-scanning-configuration scanOnPush=true \
  --region $AWS_REGION

aws ecr get-login-password --region $AWS_REGION | \
  docker login --username AWS --password-stdin ${AWS_ACCOUNT_ID}.dkr.ecr.${AWS_REGION}.amazonaws.com

docker build -t ${AWS_ACCOUNT_ID}.dkr.ecr.${AWS_REGION}.amazonaws.com/customer-loyalty:latest .
docker push ${AWS_ACCOUNT_ID}.dkr.ecr.${AWS_REGION}.amazonaws.com/customer-loyalty:latest
```

### Step 3.2: Amazon S3 Bucket for Loyalty Reports
```bash
aws s3api create-bucket \
  --bucket $S3_REPORT_BUCKET \
  --region $AWS_REGION \
  --create-bucket-configuration LocationConstraint=$AWS_REGION

aws s3api put-public-access-block \
  --bucket $S3_REPORT_BUCKET \
  --public-access-block-configuration "BlockPublicAcls=true,IgnorePublicAcls=true,BlockPublicPolicy=true,RestrictPublicBuckets=true"
```

### Step 3.3: Amazon CloudWatch Log Group
```bash
aws logs create-log-group \
  --log-group-name /aws/batch/customer-loyalty \
  --region $AWS_REGION

aws logs put-retention-policy \
  --log-group-name /aws/batch/customer-loyalty \
  --retention-in-days 30 \
  --region $AWS_REGION
```

### Step 3.4: Amazon RDS for PostgreSQL
1. Create an RDS PostgreSQL 16 instance in **private subnets** with database name `loyaltydb`.
2. Enable **Manage master credentials in AWS Secrets Manager** (note the Secret ARN).
3. Configure the RDS Security Group to allow inbound TCP port `5432` **only** from the AWS Batch Fargate Security Group.

### Step 3.5: AWS Batch Compute Environment & Job Queue (Fargate)
1. **Compute Environment** (`customer-loyalty-fargate-ce`):
   - Type: Managed, Orchestration: **Fargate**.
   - Subnets: Private subnets with NAT Gateway (or VPC endpoints for ECR, S3, Secrets Manager, and CloudWatch Logs).
   - Security Group: Batch Fargate SG (outbound 443 to AWS APIs, outbound 5432 to RDS SG).
2. **Job Queue** (`customer-loyalty-job-queue`):
   - Priority: `1`, Connected Compute Environment: `customer-loyalty-fargate-ce`.

### Step 3.6: Register AWS Batch Job Definition
Replace placeholders (`<AWS_ACCOUNT_ID>`, `<AWS_REGION>`, `<IMAGE_TAG>`, `<RDS_ENDPOINT>`, `<RDS_SECRET_ARN>`, `<S3_REPORT_BUCKET>`) in `aws/batch-job-definition.json` and run:
```bash
aws batch register-job-definition \
  --cli-input-json file://aws/batch-job-definition.json \
  --region $AWS_REGION
```

### Step 3.7: Schedule Jobs with Amazon EventBridge
Create three EventBridge scheduled rules targeting `customer-loyalty-job-queue` using `LoyaltyEventBridgeBatchRole` and overriding `containerOverrides.command`:

1. **Point Calculation Job** (e.g. daily at 01:00 JST = `cron(0 16 * * ? *)` UTC):
   ```json
   {
     "ContainerOverrides": {
       "Command": ["--spring.batch.job.enabled=true", "--spring.batch.job.name=pointCalculationJob"]
     }
   }
   ```
2. **Point Expiration Job** (e.g. daily at 02:00 JST = `cron(0 17 * * ? *)` UTC):
   ```json
   {
     "ContainerOverrides": {
       "Command": ["--spring.batch.job.enabled=true", "--spring.batch.job.name=pointExpirationJob"]
     }
   }
   ```
3. **Loyalty Report Job** (e.g. daily at 03:00 JST = `cron(0 18 * * ? *)` UTC):
   ```json
   {
     "ContainerOverrides": {
       "Command": ["--spring.batch.job.enabled=true", "--spring.batch.job.name=loyaltyReportJob"]
     }
   }
   ```

> **Tip:** To pass unique Spring Batch `JobParameters` on each scheduled run if needed, you can append a timestamp parameter or use EventBridge Input Transformer, though Spring Batch 5 with `JpaCursorItemReader` (`saveState(false)`) also supports re-running with a unique `run.id` parameter.
