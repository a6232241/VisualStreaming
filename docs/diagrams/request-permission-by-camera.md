```mermaid
graph LR
    %% 主流程節點
    Start([觸發 onCreate]) --> Check{是否已獲得<br/>相機權限？}
    Check -- true --> Launch([啟動相機])
    Check -- false --> Rationale{是否顯示<br/>教育說明？}
    
    %% 主流程分支
    Rationale -- true --> EduDialog[顯示教育說明彈窗]
    EduDialog --> UserAgree{使用者<br/>同意說明？}
    UserAgree -- false --> Hint1[提示：需手動開啟權限]
    UserAgree -- true --> ActionReq1[[觸發系統權限請求流程]]

    Hint1 --> CloseApp([關閉 App])
    
    Rationale -- false --> IsPermanentlyDenied{是否曾勾選<br/>「不再詢問」？}
    IsPermanentlyDenied -- false --> ActionReq1
    IsPermanentlyDenied -- true --> DeniedDialog[顯示已被停用彈窗]

    DeniedDialog --> DeniedAgreeToSetting{使用者<br/>同意前往設定？}
    DeniedAgreeToSetting -- true --> OpenSettings([開啟 App 設定])
    DeniedAgreeToSetting -- false --> Hint1

    ActionReq1 --> PermissionResult{使用者<br/>點擊同意？}
    PermissionResult -- false --> Rationale
    PermissionResult -- true --> LaunchSub([啟動相機])

    %% 樣式設定
    style ActionReq1 fill:#e1f5fe,stroke:#01579b,stroke-width:2px
    style Launch fill:#c8e6c9,stroke:#2e7d32
    style LaunchSub fill:#c8e6c9,stroke:#2e7d32
    style Hint1 fill:#fff9c4,stroke:#fbc02d
    style OpenSettings fill:#ffd8b1,stroke:#d35400
    style CloseApp fill:#ffcdd2,stroke:#c62828
```