#import "AndroidWallpaper.h"

#import <React/RCTLog.h>

@implementation AndroidWallpaper
RCT_EXPORT_MODULE()

- (NSNumber *)multiply:(double)a b:(double)b {
    NSNumber *result = @(a * b);

    return result;
}

// iOS has no public API for changing the wallpaper.
- (NSNumber *)isSetWallpaperAllowed {
    return @NO;
}

- (void)setWallpaper:(NSString *)imageUrl
         whichScreen:(NSString *)whichScreen
             resolve:(RCTPromiseResolveBlock)resolve
              reject:(RCTPromiseRejectBlock)reject {
    reject(@"E_UNSUPPORTED", @"Setting the wallpaper is only supported on Android", nil);
}

- (void)getCropSetWallpaper:(NSString *)imageUrl whichScreen:(NSString *)whichScreen {
    RCTLogWarn(@"getCropSetWallpaper is only supported on Android");
}

- (void)scheduleWallpapers:(NSArray *)urls
                 frequency:(NSString *)frequency
               whichScreen:(NSString *)whichScreen
                   resolve:(RCTPromiseResolveBlock)resolve
                    reject:(RCTPromiseRejectBlock)reject {
    reject(@"E_UNSUPPORTED", @"Scheduling wallpapers is not supported on iOS", nil);
}

- (void)cancelScheduledWallpapers:(RCTPromiseResolveBlock)resolve
                           reject:(RCTPromiseRejectBlock)reject {
    reject(@"E_UNSUPPORTED", @"Scheduling wallpapers is not supported on iOS", nil);
}

- (void)getScheduleStatus:(RCTPromiseResolveBlock)resolve
                   reject:(RCTPromiseRejectBlock)reject {
    resolve(nil);
}

- (std::shared_ptr<facebook::react::TurboModule>)getTurboModule:
    (const facebook::react::ObjCTurboModule::InitParams &)params
{
    return std::make_shared<facebook::react::NativeAndroidWallpaperSpecJSI>(params);
}

@end
