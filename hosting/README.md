# Public content hosting

This folder contains the privacy policy and the CloudFormation template for
`public-content-hosting.amandeep.ca`. CloudFront serves public HTTPS requests
from a versioned S3 bucket with public access blocked.

## First deployment

1. Request a public ACM certificate for the hostname in `us-east-1`. Add the
   ACM validation CNAME in Cloudflare as DNS only and leave it in place for
   certificate renewal.
2. Deploy `public-content-hosting.yaml` as the `public-content-hosting`
   CloudFormation stack in `us-east-1` with the issued certificate ARN.
3. Add a DNS-only Cloudflare CNAME for `public-content-hosting`, using the
   stack’s `DnsTarget` output as the target.

## Publish the privacy policy

From the repository root, set `CONTENT_BUCKET` and `DISTRIBUTION_ID` from
the stack’s `BucketName` and `DistributionId` outputs. Upload the icon before
the policy so its relative URL resolves on first load.

```sh
app_path=apps/nyc-airports-security-lines

aws s3 cp hosting/nyc-airports-security-lines.webp \
  "s3://${CONTENT_BUCKET}/${app_path}/nyc-airports-security-lines.webp" \
  --content-type image/webp --cache-control 'public, max-age=300'

aws s3 cp hosting/privacy.html "s3://${CONTENT_BUCKET}/${app_path}/privacy" \
  --content-type 'text/html; charset=utf-8' --cache-control 'public, max-age=300'

aws cloudfront create-invalidation --distribution-id "$DISTRIBUTION_ID" \
  --paths "/${app_path}/privacy" "/${app_path}/nyc-airports-security-lines.webp"
```

Verify the HTML and icon over HTTPS before changing the app and Play Console
links to `https://public-content-hosting.amandeep.ca/apps/nyc-airports-security-lines/privacy`.
Older app versions still link to the Flycricket page.

Other public files can use their own object paths in the same bucket. Each
object key becomes a URL path on the hostname. Set the content type and cache
lifetime when uploading each file.
