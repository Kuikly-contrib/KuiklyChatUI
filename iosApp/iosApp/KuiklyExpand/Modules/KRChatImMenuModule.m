#import "KRChatImMenuModule.h"

#import <OpenKuiklyIOSRender/NSObject+KR.h>
#import <objc/runtime.h>

@interface KRMenuTapBlockTarget : NSObject
@property (nonatomic, copy) void (^handler)(void);
- (void)invoke;
@end

@implementation KRMenuTapBlockTarget
- (void)invoke {
    if (self.handler) {
        self.handler();
    }
}
@end

static const void *kKRMenuTapBlockTargetKey = &kKRMenuTapBlockTargetKey;

static void KRMenuAttachTapAction(UIView *view, void (^handler)(void)) {
    view.userInteractionEnabled = YES;
    KRMenuTapBlockTarget *target = [[KRMenuTapBlockTarget alloc] init];
    target.handler = handler;
    objc_setAssociatedObject(view, kKRMenuTapBlockTargetKey, target, OBJC_ASSOCIATION_RETAIN_NONATOMIC);
    UITapGestureRecognizer *tap = [[UITapGestureRecognizer alloc] initWithTarget:target action:@selector(invoke)];
    [view addGestureRecognizer:tap];
}

static UIVisualEffect *KRMenuMakeGlassOrBlurEffect(UIBlurEffectStyle fallbackStyle) {
    Class glassCls = NSClassFromString(@"UIGlassEffect");
    if (glassCls) {
        SEL sel = NSSelectorFromString(@"effectWithStyle:");
        if ([glassCls respondsToSelector:sel]) {
            NSMethodSignature *sig = [glassCls methodSignatureForSelector:sel];
            NSInvocation *inv = [NSInvocation invocationWithMethodSignature:sig];
            [inv setTarget:glassCls];
            [inv setSelector:sel];
            NSInteger style = 0; // UIGlassEffectStyleRegular
            [inv setArgument:&style atIndex:2];
            [inv invoke];
            __unsafe_unretained UIVisualEffect *effect = nil;
            [inv getReturnValue:&effect];
            if (effect) {
                return effect;
            }
        }
    }
    return [UIBlurEffect effectWithStyle:fallbackStyle];
}

@implementation KRChatImMenuModule

TDF_EXPORT_MODULE(KRChatImMenuModule)

@synthesize hr_rootView;

- (void)showNativeMessageMenu:(NSDictionary *)args {
    NSDictionary *params = [args[KR_PARAM_KEY] hr_stringToDictionary];
    KuiklyRenderCallback callback = args[KR_CALLBACK_KEY];
    if (!params || !callback) {
        return;
    }
    dispatch_async(dispatch_get_main_queue(), ^{
        UIView *rootView = self.hr_rootView;
        UIWindow *window = rootView.window;
        if (!window) {
            for (UIWindowScene *scene in UIApplication.sharedApplication.connectedScenes) {
                if (scene.activationState == UISceneActivationStateForegroundActive &&
                    [scene isKindOfClass:[UIWindowScene class]]) {
                    for (UIWindow *w in ((UIWindowScene *)scene).windows) {
                        if (w.isKeyWindow) { window = w; break; }
                    }
                }
                if (window) break;
            }
        }
        if (!window) {
            callback(@{ @"actionId": @"" });
            return;
        }

        if (@available(iOS 10.0, *)) {
            UIImpactFeedbackGenerator *haptic = [[UIImpactFeedbackGenerator alloc] initWithStyle:UIImpactFeedbackStyleMedium];
            [haptic impactOccurred];
        }

        CGFloat x = [params[@"x"] doubleValue];
        CGFloat y = [params[@"y"] doubleValue];
        CGFloat w = MAX([params[@"width"] doubleValue], 60.0);
        CGFloat h = MAX([params[@"height"] doubleValue], 36.0);
        CGRect anchorInWindow = rootView ? [rootView convertRect:CGRectMake(x, y, w, h) toView:window] : CGRectMake(x, y, w, h);

        BOOL isMine = [params[@"isMine"] boolValue];
        NSString *text = params[@"text"] ?: @"";
        NSString *imageUri = params[@"imageUri"] ?: @"";
        NSString *timeStr = params[@"time"] ?: @"";
        NSArray *reactions = [params[@"reactions"] isKindOfClass:[NSArray class]] ? params[@"reactions"] : @[];
        NSArray *actions = [params[@"actions"] isKindOfClass:[NSArray class]] ? params[@"actions"] : @[];

        UIView *overlay = [[UIView alloc] initWithFrame:window.bounds];
        overlay.alpha = 0.0;

        UIBlurEffect *bgBlur = [UIBlurEffect effectWithStyle:UIBlurEffectStyleSystemUltraThinMaterial];
        UIVisualEffectView *blurView = [[UIVisualEffectView alloc] initWithEffect:bgBlur];
        blurView.frame = overlay.bounds;
        blurView.autoresizingMask = UIViewAutoresizingFlexibleWidth | UIViewAutoresizingFlexibleHeight;
        [overlay addSubview:blurView];

        UIView *dimView = [[UIView alloc] initWithFrame:overlay.bounds];
        dimView.backgroundColor = [UIColor colorWithWhite:0 alpha:0.12];
        dimView.autoresizingMask = UIViewAutoresizingFlexibleWidth | UIViewAutoresizingFlexibleHeight;
        [overlay addSubview:dimView];

        __block BOOL dismissed = NO;
        void (^dismissWithAction)(NSString *) = ^(NSString *actionId) {
            if (dismissed) return;
            dismissed = YES;
            [UIView animateWithDuration:0.18 animations:^{
                overlay.alpha = 0.0;
            } completion:^(BOOL finished) {
                [overlay removeFromSuperview];
                callback(@{ @"actionId": actionId ?: @"" });
            }];
        };

        KRMenuAttachTapAction(dimView, ^{
            dismissWithAction(@"");
        });

        UIEdgeInsets safe = window.safeAreaInsets;
        CGFloat screenW = window.bounds.size.width;
        CGFloat screenH = window.bounds.size.height;
        CGFloat margin = 16.0;
        CGFloat rowHeight = 46.0;
        CGFloat menuW = 224.0;
        CGFloat menuH = actions.count * rowHeight;
        CGFloat reactionH = reactions.count > 0 ? 46.0 : 0.0;
        CGFloat gap = 10.0;

        UIImage *loadedImage = nil;
        if (imageUri.length > 0) {
            NSString *cleanPath = [imageUri hasPrefix:@"assets://"] ? [imageUri substringFromIndex:9] : imageUri;
            NSString *fileName = [cleanPath lastPathComponent];
            NSString *ext = [fileName pathExtension];
            NSString *nameNoExt = [fileName stringByDeletingPathExtension];
            NSString *dir = [cleanPath stringByDeletingLastPathComponent];
            NSString *bundlePath = dir.length > 0
                ? [[NSBundle mainBundle] pathForResource:nameNoExt ofType:ext inDirectory:dir]
                : nil;
            if (!bundlePath) {
                bundlePath = [[NSBundle mainBundle] pathForResource:nameNoExt ofType:ext];
            }
            if (!bundlePath && cleanPath.length > 0) {
                bundlePath = [[NSBundle mainBundle] pathForResource:nameNoExt ofType:ext inDirectory:[@"assets" stringByAppendingPathComponent:dir]];
            }
            if (bundlePath) {
                loadedImage = [UIImage imageWithContentsOfFile:bundlePath];
            }
        }

        CGFloat bubbleW = MIN(MAX(anchorInWindow.size.width, 100.0), screenW - margin * 2.0);
        UILabel *textLbl = nil;
        CGFloat bubbleH = MAX(anchorInWindow.size.height, 40.0);
        if (!loadedImage) {
            textLbl = [[UILabel alloc] initWithFrame:CGRectMake(14, 10, bubbleW - 28, 0)];
            textLbl.text = timeStr.length > 0 ? [NSString stringWithFormat:@"%@  %@", text, timeStr] : text;
            textLbl.font = [UIFont systemFontOfSize:15];
            textLbl.textColor = isMine ? UIColor.whiteColor : UIColor.labelColor;
            textLbl.numberOfLines = 0;
            CGSize fit = [textLbl sizeThatFits:CGSizeMake(bubbleW - 28.0, CGFLOAT_MAX)];
            textLbl.frame = CGRectMake(14, 10, bubbleW - 28.0, ceil(fit.height));
            bubbleH = MAX(anchorInWindow.size.height, ceil(fit.height) + 20.0);
        }

        CGFloat bubbleX = MAX(margin, MIN(anchorInWindow.origin.x, screenW - margin - bubbleW));
        CGFloat minBubbleY = safe.top + reactionH + gap + 8.0;
        CGFloat bubbleY = MAX(minBubbleY, anchorInWindow.origin.y);
        CGFloat totalBottom = bubbleY + bubbleH + gap + menuH + safe.bottom + 16.0;
        if (totalBottom > screenH && (bubbleH + reactionH + menuH + gap * 2 + safe.top + safe.bottom + 24.0 <= screenH)) {
            bubbleY = MAX(minBubbleY, screenH - safe.bottom - menuH - gap - bubbleH - 16.0);
        }

        UIScrollView *scrollView = [[UIScrollView alloc] initWithFrame:overlay.bounds];
        scrollView.autoresizingMask = UIViewAutoresizingFlexibleWidth | UIViewAutoresizingFlexibleHeight;
        scrollView.showsVerticalScrollIndicator = NO;
        scrollView.alwaysBounceVertical = (bubbleY + bubbleH + gap + menuH + safe.bottom + 16.0 > screenH);
        KRMenuAttachTapAction(scrollView, ^{
            dismissWithAction(@"");
        });
        [overlay addSubview:scrollView];

        // 1. Reaction pill above bubble (iOS 26 Liquid Glass / ChromeMaterial)
        UIVisualEffectView *reactionCard = nil;
        if (reactions.count > 0) {
            CGFloat pillW = MIN(screenW - margin * 2.0, reactions.count * 44.0 + 16.0);
            CGFloat pillX = isMine ? MAX(margin, bubbleX + bubbleW - pillW) : bubbleX;
            pillX = MAX(margin, MIN(pillX, screenW - margin - pillW));
            reactionCard = [[UIVisualEffectView alloc] initWithEffect:KRMenuMakeGlassOrBlurEffect(UIBlurEffectStyleSystemChromeMaterial)];
            reactionCard.frame = CGRectMake(pillX, bubbleY - reactionH - gap, pillW, reactionH);
            reactionCard.layer.cornerRadius = reactionH / 2.0;
            reactionCard.clipsToBounds = YES;
            UIStackView *stack = [[UIStackView alloc] initWithFrame:CGRectInset(reactionCard.bounds, 8, 0)];
            stack.axis = UILayoutConstraintAxisHorizontal;
            stack.distribution = UIStackViewDistributionFillEqually;
            for (NSString *emoji in reactions) {
                UILabel *lbl = [[UILabel alloc] init];
                lbl.text = emoji;
                lbl.font = [UIFont systemFontOfSize:22];
                lbl.textAlignment = NSTextAlignmentCenter;
                KRMenuAttachTapAction(lbl, ^{
                    dismissWithAction([NSString stringWithFormat:@"react:%@", emoji]);
                });
                [stack addArrangedSubview:lbl];
            }
            [reactionCard.contentView addSubview:stack];
            [scrollView addSubview:reactionCard];
        }

        // 2. Highlighted floating message bubble at exact anchor position
        UIView *bubble = [[UIView alloc] initWithFrame:CGRectMake(bubbleX, bubbleY, bubbleW, bubbleH)];
        bubble.backgroundColor = isMine ? [UIColor colorWithRed:0.255 green:0.412 blue:0.882 alpha:1.0] : UIColor.systemBackgroundColor;
        bubble.layer.cornerRadius = 18.0;
        bubble.layer.shadowColor = UIColor.blackColor.CGColor;
        bubble.layer.shadowOpacity = 0.14;
        bubble.layer.shadowRadius = 14.0;
        bubble.layer.shadowOffset = CGSizeMake(0, 4);

        if (loadedImage) {
            UIImageView *imgView = [[UIImageView alloc] initWithFrame:bubble.bounds];
            imgView.image = loadedImage;
            imgView.contentMode = UIViewContentModeScaleAspectFill;
            imgView.layer.cornerRadius = 18.0;
            imgView.clipsToBounds = YES;
            [bubble addSubview:imgView];
        } else if (textLbl) {
            [bubble addSubview:textLbl];
        }
        [scrollView addSubview:bubble];

        // 3. Liquid Glass / frosted action menu below bubble
        CGFloat menuX = isMine ? (bubbleX + bubbleW - menuW) : bubbleX;
        menuX = MAX(margin, MIN(menuX, screenW - margin - menuW));
        CGFloat menuY = bubbleY + bubbleH + gap;
        UIVisualEffectView *menuCard = [[UIVisualEffectView alloc] initWithEffect:KRMenuMakeGlassOrBlurEffect(UIBlurEffectStyleSystemChromeMaterial)];
        menuCard.frame = CGRectMake(menuX, menuY, menuW, menuH);
        menuCard.layer.cornerRadius = 20.0;
        menuCard.clipsToBounds = YES;

        for (NSUInteger i = 0; i < actions.count; i++) {
            NSDictionary *act = actions[i];
            NSString *actId = act[@"id"] ?: @"";
            NSString *title = act[@"title"] ?: @"";
            NSString *iconName = act[@"icon"] ?: @"";
            BOOL destructive = [act[@"destructive"] boolValue];

            UIView *row = [[UIView alloc] initWithFrame:CGRectMake(0, i * rowHeight, menuW, rowHeight)];
            UIColor *tint = destructive ? UIColor.systemRedColor : UIColor.labelColor;

            if (iconName.length > 0) {
                UIImageView *iconView = [[UIImageView alloc] initWithFrame:CGRectMake(16, (rowHeight - 19) / 2.0, 19, 19)];
                iconView.contentMode = UIViewContentModeScaleAspectFit;
                iconView.tintColor = tint;
                iconView.image = [UIImage systemImageNamed:iconName];
                [row addSubview:iconView];
            }

            UILabel *titleLbl = [[UILabel alloc] initWithFrame:CGRectMake(46, 0, menuW - 62, rowHeight)];
            titleLbl.text = title;
            titleLbl.font = [UIFont systemFontOfSize:16 weight:UIFontWeightRegular];
            titleLbl.textColor = tint;
            [row addSubview:titleLbl];

            if (i + 1 < actions.count) {
                UIView *sep = [[UIView alloc] initWithFrame:CGRectMake(0, rowHeight - 0.5, menuW, 0.5)];
                sep.backgroundColor = [UIColor.separatorColor colorWithAlphaComponent:0.35];
                [row addSubview:sep];
            }

            KRMenuAttachTapAction(row, ^{
                dismissWithAction(actId);
            });
            [menuCard.contentView addSubview:row];
        }
        [scrollView addSubview:menuCard];
        scrollView.contentSize = CGSizeMake(screenW, MAX(screenH, menuY + menuH + safe.bottom + 24.0));

        menuCard.transform = CGAffineTransformMakeScale(0.86, 0.86);
        if (reactionCard) {
            reactionCard.transform = CGAffineTransformMakeScale(0.86, 0.86);
        }
        [window addSubview:overlay];

        [UIView animateWithDuration:0.32
                              delay:0
             usingSpringWithDamping:0.78
              initialSpringVelocity:0.4
                            options:UIViewAnimationOptionCurveEaseOut
                         animations:^{
            overlay.alpha = 1.0;
            menuCard.transform = CGAffineTransformIdentity;
            if (reactionCard) {
                reactionCard.transform = CGAffineTransformIdentity;
            }
        } completion:nil];
    });
}

@end
