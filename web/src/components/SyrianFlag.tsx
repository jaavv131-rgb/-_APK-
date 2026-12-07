import React from 'react';

interface SyrianFlagProps {
  width?: number;
  height?: number;
  className?: string;
}

/**
 * Official Syrian Flag with Green (#007A3D) top, White (#FFFFFF) middle with three Red stars (#CE1126), Black (#0D1110) bottom.
 */
export const SyrianFlag: React.FC<SyrianFlagProps> = ({
  width = 36,
  height = 24,
  className = '',
}) => (
  <svg
    width={width}
    height={height}
    viewBox="0 0 90 60"
    className={className}
    role="img"
    aria-label="علم سوريا"
    style={{ borderRadius: 4, boxShadow: '0 2px 6px rgba(0,0,0,0.2)', flexShrink: 0 }}
  >
    <rect width="90" height="20" y="0" fill="#007A3D" />
    <rect width="90" height="20" y="20" fill="#FFFFFF" />
    <rect width="90" height="20" y="40" fill="#0D1110" />
    {[22, 45, 68].map((cx) => (
      <polygon
        key={cx}
        fill="#CE1126"
        points={`${cx},23 ${cx + 2.1},28.5 ${cx + 7.8},28.5 ${cx + 3.2},32 ${cx + 4.9},37.5 ${cx},34.1 ${cx - 4.9},37.5 ${cx - 3.2},32 ${cx - 7.8},28.5 ${cx - 2.1},28.5`}
      />
    ))}
  </svg>
);
