import 'dart:math' as math;
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import '../theme/app_theme.dart';

/// زر نجمة احترافي بأنميشن ارتداد (Bounce) وهالة ذهبية متفجرة عند الحفظ/المفضلة
class AnimatedStarButton extends StatefulWidget {
  final bool isFavorite;
  final VoidCallback onPressed;
  final double size;

  const AnimatedStarButton({
    super.key,
    required this.isFavorite,
    required this.onPressed,
    this.size = 24,
  });

  @override
  State<AnimatedStarButton> createState() => _AnimatedStarButtonState();
}

class _AnimatedStarButtonState extends State<AnimatedStarButton>
    with SingleTickerProviderStateMixin {
  late final AnimationController _ctrl;
  late final Animation<double> _scale;
  late final Animation<double> _halo;

  @override
  void initState() {
    super.initState();
    _ctrl = AnimationController(
      vsync: this,
      duration: const Duration(milliseconds: 520),
    );
    _scale = TweenSequence<double>([
      TweenSequenceItem(
        tween: Tween(begin: 1.0, end: 1.38)
            .chain(CurveTween(curve: Curves.easeOut)),
        weight: 40,
      ),
      TweenSequenceItem(
        tween: Tween(begin: 1.38, end: 0.90)
            .chain(CurveTween(curve: Curves.easeInOut)),
        weight: 30,
      ),
      TweenSequenceItem(
        tween: Tween(begin: 0.90, end: 1.0)
            .chain(CurveTween(curve: Curves.elasticOut)),
        weight: 30,
      ),
    ]).animate(_ctrl);

    _halo = CurvedAnimation(parent: _ctrl, curve: Curves.easeOutCubic);
  }

  @override
  void dispose() {
    _ctrl.dispose();
    super.dispose();
  }

  @override
  void didUpdateWidget(covariant AnimatedStarButton oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (!oldWidget.isFavorite && widget.isFavorite) {
      HapticFeedback.lightImpact();
      _ctrl.forward(from: 0);
    }
  }

  @override
  Widget build(BuildContext context) {
    return IconButton(
      tooltip: widget.isFavorite ? 'إزالة من المفضلة' : 'حفظ في المفضلة',
      onPressed: () {
        if (!widget.isFavorite) {
          HapticFeedback.lightImpact();
          _ctrl.forward(from: 0);
        }
        widget.onPressed();
      },
      icon: AnimatedBuilder(
        animation: _ctrl,
        builder: (_, __) {
          final haloVal = _halo.value;
          return SizedBox(
            width: widget.size + 14,
            height: widget.size + 14,
            child: Stack(
              alignment: Alignment.center,
              children: [
                if (haloVal > 0 && haloVal < 1)
                  Transform.scale(
                    scale: 0.6 + haloVal * 1.15,
                    child: Container(
                      width: widget.size + 8,
                      height: widget.size + 8,
                      decoration: BoxDecoration(
                        shape: BoxShape.circle,
                        border: Border.all(
                          color: AppTheme.gold.withOpacity(1 - haloVal),
                          width: 2.2 * (1 - haloVal) + 0.5,
                        ),
                      ),
                    ),
                  ),
                Transform.rotate(
                  angle: haloVal < 1 ? math.sin(haloVal * math.pi * 2) * 0.18 : 0,
                  child: Transform.scale(
                    scale: _scale.value,
                    child: Icon(
                      widget.isFavorite ? Icons.star_rounded : Icons.star_outline_rounded,
                      size: widget.size,
                      color: widget.isFavorite
                          ? AppTheme.goldBright
                          : Theme.of(context).iconTheme.color,
                    ),
                  ),
                ),
              ],
            ),
          );
        },
      ),
    );
  }
}
